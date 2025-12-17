package com.sklad.service;

import com.sklad.model.SkladItem;
import com.sklad.model.SkladSumRow;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;

import java.io.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class SkladService {

    // Поточний склад (дані у таблиці)
    private final ObservableList<SkladItem> items = FXCollections.observableArrayList();
    private final FilteredList<SkladItem> filtered = new FilteredList<>(items, x -> true);
    private final SortedList<SkladItem> sorted = new SortedList<>(filtered);

    // Підсумки
    private final ObservableList<SkladSumRow> sums = FXCollections.observableArrayList();

    // Довідники
    private final ObservableList<String> groupCatalog = FXCollections.observableArrayList();
    private final ObservableList<String> currencyCatalog = FXCollections.observableArrayList();

    // Курси: 1 <валюта> = rate UAH
    private final Map<String, BigDecimal> ratesToUAH = new LinkedHashMap<>();

    // === Склади (multi-warehouse) ===
    private final ObservableList<String> warehouseNames = FXCollections.observableArrayList();
    private final Map<String, List<SkladItem>> warehousesData = new LinkedHashMap<>();
    private final StringProperty currentWarehouse = new SimpleStringProperty("Основний");

    private String filtrCriteria = "";
    private String sortCriteria = "";
    private int nextNpp = 1;

    public SkladService() {
        createDovGrupa();
        createCurrenciesAndDefaultRates();

        // Стартовий склад
        warehouseNames.add("Основний");
        warehousesData.put("Основний", new ArrayList<>());
        selectWarehouse("Основний");

        refreshSums();
    }

    // ===== Доступ до даних =====
    public ObservableList<SkladItem> getViewItems() { return sorted; }
    public ObservableList<SkladSumRow> getSums() { return sums; }
    public ObservableList<String> getGroupCatalog() { return groupCatalog; }
    public ObservableList<String> getCurrencyCatalog() { return currencyCatalog; }

    public ObservableList<String> getWarehouseNames() { return warehouseNames; }
    public String getCurrentWarehouse() { return currentWarehouse.get(); }
    public StringProperty currentWarehouseProperty() { return currentWarehouse; }

    public String getFiltrCriteria() { return filtrCriteria; }
    public String getSortCriteria() { return sortCriteria; }

    // ===== Валюти =====
    public BigDecimal getRateToUAH(String currency) {
        String c = (currency == null || currency.isBlank()) ? "UAH" : currency.trim().toUpperCase(Locale.ROOT);
        return ratesToUAH.getOrDefault(c, BigDecimal.ONE);
    }

    public Map<String, BigDecimal> getRatesSnapshot() {
        return new LinkedHashMap<>(ratesToUAH);
    }

    public void setRateToUAH(String currency, BigDecimal rate) {
        if (currency == null || currency.isBlank()) return;
        String c = currency.trim().toUpperCase(Locale.ROOT);
        if (rate == null || rate.compareTo(BigDecimal.ZERO) <= 0) return;
        ratesToUAH.put(c, rate);
        recalcAll();
    }

    // ===== Склади: додати/видалити/перемкнути =====
    public void addWarehouse(String name) {
        String n = normalizeWarehouseName(name);
        if (n.isBlank()) throw new IllegalArgumentException("Назва складу порожня.");
        if (warehousesData.containsKey(n)) throw new IllegalArgumentException("Такий склад вже існує: " + n);

        saveCurrentWarehouseSnapshot();

        warehousesData.put(n, new ArrayList<>());
        warehouseNames.add(n);
        selectWarehouse(n);
    }

    public void deleteCurrentWarehouse() {
        String cur = getCurrentWarehouse();
        if (warehouseNames.size() <= 1) {
            // якщо це останній склад — просто очищаємо дані
            items.clear();
            nextNpp = 1;
            warehousesData.put(cur, new ArrayList<>());
            refreshSums();
            return;
        }

        // Видаляємо поточний
        warehousesData.remove(cur);
        warehouseNames.remove(cur);

        // Перемикаємось на перший у списку
        String next = warehouseNames.get(0);
        selectWarehouse(next);
    }

    public void selectWarehouse(String name) {
        String target = normalizeWarehouseName(name);
        if (target.isBlank()) return;
        if (!warehousesData.containsKey(target)) return;

        String cur = getCurrentWarehouse();
        if (!Objects.equals(cur, target)) {
            saveCurrentWarehouseSnapshot();
            loadWarehouseSnapshot(target);
            currentWarehouse.set(target);
        } else {
            // якщо той самий — просто гарантуємо коректність
            loadWarehouseSnapshot(target);
        }

        applyFilter(filtrCriteria);
        applySort(sortCriteria);
        refreshSums();
    }

    private void saveCurrentWarehouseSnapshot() {
        String cur = getCurrentWarehouse();
        warehousesData.put(cur, snapshotCurrent());
    }

    private void loadWarehouseSnapshot(String name) {
        List<SkladItem> data = warehousesData.getOrDefault(name, new ArrayList<>());
        items.setAll(data.stream().map(SkladService::copyOf).toList());
        renumberNpp();
        recalcAll();
    }

    private List<SkladItem> snapshotCurrent() {
        return items.stream().map(SkladService::copyOf).toList();
    }

    private static String normalizeWarehouseName(String s) {
        if (s == null) return "";
        return s.trim();
    }

    private static String safeFileName(String s) {
        if (s == null || s.isBlank()) return "Sklad";
        // просте очищення від символів, які не люблять файли
        return s.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
    }

    // ===== CRUD =====
    public void addRow(String grupa, String nazva, String vyrobnyk, int kilkist, BigDecimal cina, String valuta) {
        SkladItem it = new SkladItem(nextNpp++, grupa, nazva, vyrobnyk, kilkist, normalizeMoney(cina), valuta);
        items.add(it);
        recalcRow(it);
        refreshSums();
    }

    public void deleteItems(List<SkladItem> toDelete) {
        if (toDelete == null || toDelete.isEmpty()) return;
        items.removeAll(toDelete);
        renumberNpp();
        refreshSums();
    }

    private void renumberNpp() {
        int i = 1;
        for (SkladItem it : items) it.setNpp(i++);
        nextNpp = i;
    }

    // ===== Перерахунок (ВАРТІСТЬ У ГРН) =====
    public void recalcRow(SkladItem it) {
        if (it == null) return;

        it.setCina(normalizeMoney(it.getCina()));

        BigDecimal price = safeMoney(it.getCina());              // у валюті item.valuta
        BigDecimal rate = getRateToUAH(it.getValuta());          // курс до грн
        BigDecimal qty = BigDecimal.valueOf(it.getKilkist());

        // ВАЖЛИВО: спочатку переводимо ціну в грн, потім множимо на кількість
        BigDecimal priceUAH = price.multiply(rate);
        BigDecimal totalUAH = priceUAH.multiply(qty).setScale(2, RoundingMode.HALF_UP);

        it.setVartistUAH(totalUAH);
        refreshSums();
    }

    public void recalcAll() {
        for (SkladItem it : items) recalcRow(it);
        refreshSums();
    }

    // ===== Файл (окремо для кожного складу: FTabSklad_<назва>.txt) =====
    public void saveToFile() throws IOException {
        String fileName = "FTabSklad_" + safeFileName(getCurrentWarehouse()) + ".txt";
        Path file = Path.of(System.getProperty("user.dir"), fileName);

        try (BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file.toFile()), StandardCharsets.UTF_8))) {
            for (SkladItem it : items) {
                // grupa;nazva;vyrobnyk;kilkist;cina;valuta
                String line = safe(it.getGrupa()) + ";" +
                        safe(it.getNazva()) + ";" +
                        safe(it.getVyrobnyk()) + ";" +
                        it.getKilkist() + ";" +
                        normalizeMoney(it.getCina()).toPlainString() + ";" +
                        safe(it.getValuta());
                bw.write(line);
                bw.newLine();
            }
        }
    }

    public void loadFromFile() throws IOException {
        String fileName = "FTabSklad_" + safeFileName(getCurrentWarehouse()) + ".txt";
        Path file = Path.of(System.getProperty("user.dir"), fileName);
        if (!file.toFile().exists()) throw new FileNotFoundException("Не знайдено " + fileName + " у " + file);

        items.clear();
        nextNpp = 1;

        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(file.toFile()), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] p = line.split(";");
                if (p.length < 5) continue;

                String grupa = p[0].trim();
                String nazva = p[1].trim();
                String vyrobnyk = p[2].trim();
                int kilkist = Integer.parseInt(p[3].trim());
                BigDecimal cina = new BigDecimal(p[4].trim().replace(",", "."));

                String valuta = (p.length >= 6) ? p[5].trim() : "UAH";
                if (valuta.isBlank()) valuta = "UAH";

                addRow(grupa, nazva, vyrobnyk, kilkist, cina, valuta);
            }
        }

        refreshSums();
        applyFilter(filtrCriteria);
        applySort(sortCriteria);

        // збережемо у пам'яті складів (щоб при перемиканні дані не губились)
        saveCurrentWarehouseSnapshot();
    }

    // ===== Фільтр/Сортування/Пошук =====
    public void applyFilter(String criteria) {
        filtrCriteria = (criteria == null) ? "" : criteria.trim();
        filtered.setPredicate(FilterEngine.buildPredicate(filtrCriteria));
        refreshSums();
    }

    public void clearFilter() { applyFilter(""); }

    public void applySort(String criteria) {
        sortCriteria = (criteria == null) ? "" : criteria.trim();
        sorted.setComparator(SortEngine.buildComparator(sortCriteria));
        refreshSums();
    }

    public void sortByGroupDefault() { applySort("Група, Назва"); }

    public int findIndexByNazvaInView(String nazva) {
        if (nazva == null) return -1;
        String target = nazva.trim();
        if (target.isEmpty()) return -1;

        for (int i = 0; i < sorted.size(); i++) {
            if (Objects.equals(sorted.get(i).getNazva(), target)) return i;
        }
        return -1;
    }

    // ===== Підсумки =====
    public void refreshSums() {
        Map<String, BigDecimal> map = sorted.stream()
                .collect(Collectors.groupingBy(
                        it -> safe(it.getGrupa()),
                        TreeMap::new,
                        Collectors.reducing(BigDecimal.ZERO, it -> safeMoney(it.getVartistUAH()), BigDecimal::add)
                ));

        sums.setAll(map.entrySet().stream()
                .map(e -> new SkladSumRow(e.getKey(), e.getValue().setScale(2, RoundingMode.HALF_UP)))
                .toList());
    }

    // ===== Довідники =====
    public void createDovGrupa() {
        groupCatalog.clear();
        groupCatalog.addAll(
                "Книги", "CD", "DVD", "Мобілки", "Плеєри",
                "Аксессуари", "Дисплеї", "Корпуси", "Блоки живлення", "Клавіатури"
        );
    }

    private void createCurrenciesAndDefaultRates() {
        currencyCatalog.clear();
        currencyCatalog.addAll("UAH", "USD", "EUR", "PLN");

        ratesToUAH.clear();
        ratesToUAH.put("UAH", BigDecimal.ONE);
        ratesToUAH.put("USD", new BigDecimal("40.00"));
        ratesToUAH.put("EUR", new BigDecimal("43.00"));
        ratesToUAH.put("PLN", new BigDecimal("10.00"));
    }

    // ===== Helpers =====
    private static String safe(String s) { return s == null ? "" : s; }
    private static BigDecimal safeMoney(BigDecimal b) { return b == null ? BigDecimal.ZERO : b; }

    private static BigDecimal normalizeMoney(BigDecimal b) {
        if (b == null) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        return b.setScale(2, RoundingMode.HALF_UP);
    }

    private static SkladItem copyOf(SkladItem it) {
        if (it == null) return new SkladItem(0, "", "", "", 0, BigDecimal.ZERO, "UAH");
        SkladItem c = new SkladItem(
                it.getNpp(),
                it.getGrupa(),
                it.getNazva(),
                it.getVyrobnyk(),
                it.getKilkist(),
                it.getCina(),
                it.getValuta()
        );
        c.setVartistUAH(it.getVartistUAH());
        return c;
    }
}
