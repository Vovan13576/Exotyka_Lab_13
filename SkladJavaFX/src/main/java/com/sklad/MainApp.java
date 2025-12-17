package com.sklad;

import com.sklad.model.SkladItem;
import com.sklad.model.SkladSumRow;
import com.sklad.service.SkladService;
import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.print.PrinterJob;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.ComboBoxTableCell;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MainApp extends Application {

    private final SkladService service = new SkladService();

    private Stage primaryStage;

    private TableView<SkladItem> table;
    private TableView<SkladSumRow> sumTable;

    private ComboBox<String> cbSklad;

    private ComboBox<String> cbGrupa;
    private TextField tbNazva;
    private TextField tbVyrobnyk;
    private TextField tbCina;
    private TextField tbKilkist;
    private ComboBox<String> cbValuta;

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;

        MenuBar menuBar = buildMenu();
        HBox inputPanel = buildInputPanel();

        table = buildMainTable();

        VBox topArea = new VBox(menuBar, inputPanel, table);
        VBox.setVgrow(table, Priority.ALWAYS);

        sumTable = buildSumTable();
        VBox bottomArea = new VBox(new Label("Підсумки по групах (сума вартостей у грн):"), sumTable);
        bottomArea.setPadding(new Insets(8));
        VBox.setVgrow(sumTable, Priority.ALWAYS);

        SplitPane split = new SplitPane(topArea, bottomArea);
        split.setOrientation(javafx.geometry.Orientation.VERTICAL);
        split.setDividerPositions(0.70);

        BorderPane root = new BorderPane(split);
        Scene scene = new Scene(root, 1250, 740);

        stage.setTitle("ПВЄ Склад");
        stage.setScene(scene);
        stage.show();

        table.setItems(service.getViewItems());
        sumTable.setItems(service.getSums());
    }

    private MenuBar buildMenu() {
        MenuBar bar = new MenuBar();

        // ===== 📁 Файл =====
        Menu mFile = new Menu("📁 Файл");
        MenuItem miSave = new MenuItem("💾 Записати таблицю");
        MenuItem miLoad = new MenuItem("📂 Зчитати таблицю");
        MenuItem miPrint = new MenuItem("🖨️ Друк");
        MenuItem miDelete = new MenuItem("🗑️ Видалити вибране");
        mFile.getItems().addAll(miSave, miLoad, miPrint, new SeparatorMenuItem(), miDelete);

        miSave.setOnAction(e -> {
            try {
                service.saveToFile();
                alertInfo("Готово", "Таблиця записана у файл поточного складу.");
            } catch (Exception ex) {
                alertError("Помилка", "Не вдалося записати таблицю: " + ex.getMessage());
            }
        });

        miLoad.setOnAction(e -> {
            try {
                service.loadFromFile();
                alertInfo("Готово", "Таблиця зчитана з файлу поточного складу.");
            } catch (Exception ex) {
                alertError("Помилка", "Не вдалося зчитати таблицю: " + ex.getMessage());
            }
        });

        miPrint.setOnAction(e -> printTables());
        miDelete.setOnAction(e -> deleteSelectedRows());

        // ===== 🧪 Фільтр =====
        Menu mFilter = new Menu("🧪 Фільтрувати");
        MenuItem miSetFilter = new MenuItem("🧪 Встановити фільтр");
        MenuItem miClearFilter = new MenuItem("🧹 Зняти фільтр");
        mFilter.getItems().addAll(miSetFilter, miClearFilter);

        miSetFilter.setOnAction(e -> {
            TextInputDialog d = new TextInputDialog(service.getFiltrCriteria());
            d.setTitle("Фільтр");
            d.setHeaderText("Приклади:\n  Група = 'Книги' & Ціна < 70\n  Валюта = 'USD'\n  Вартість > 500");
            d.setContentText("Фільтр:");
            d.showAndWait().ifPresent(val -> {
                try {
                    service.applyFilter(val);
                } catch (Exception ex) {
                    alertError("Фільтр", "Введений фільтр не правильний: " + ex.getMessage());
                }
            });
        });

        miClearFilter.setOnAction(e -> service.clearFilter());

        // ===== ↕️ Сортування =====
        Menu mSort = new Menu("↕️ Сортувати");
        MenuItem miSetSort = new MenuItem("↕️ Встановити критерій сортування");
        MenuItem miSortByGroup = new MenuItem("📦 Сортувати по групі");
        mSort.getItems().addAll(miSetSort, miSortByGroup);

        miSetSort.setOnAction(e -> {
            TextInputDialog d = new TextInputDialog(service.getSortCriteria());
            d.setTitle("Сортування");
            d.setHeaderText("Приклад: Виробник, Ціна Desc або Валюта, Вартість Desc");
            d.setContentText("Sort:");
            d.showAndWait().ifPresent(val -> {
                try {
                    service.applySort(val);
                } catch (Exception ex) {
                    alertError("Сортування", "Критерій сортування не правильний: " + ex.getMessage());
                }
            });
        });

        miSortByGroup.setOnAction(e -> service.sortByGroupDefault());

        // ===== 🔍 Пошук =====
        Menu mSearch = new Menu("🔍 Пошук");
        MenuItem miSeek = new MenuItem("🔍 Пошук по назві");
        mSearch.getItems().add(miSeek);

        miSeek.setOnAction(e -> {
            TextInputDialog d = new TextInputDialog("");
            d.setTitle("Пошук");
            d.setHeaderText("Введіть назву товару:");
            d.setContentText("Назва:");
            d.showAndWait().ifPresent(val -> {
                int idx = service.findIndexByNazvaInView(val);
                if (idx >= 0) {
                    table.getSelectionModel().clearAndSelect(idx);
                    table.scrollTo(idx);
                } else {
                    alertInfo("Пошук", "Значення не знайдено");
                }
            });
        });

        // ===== 💱 Валюта =====
        Menu mCurrency = new Menu("💱 Валюта");
        MenuItem miRates = new MenuItem("💱 Налаштувати курси (до грн)");
        mCurrency.getItems().add(miRates);

        miRates.setOnAction(e -> editRatesDialog());

        // ===== 🏬 Склади =====
        Menu mWarehouses = new Menu("🏬 Склади");
        MenuItem miAddWh = new MenuItem("➕ Додати склад");
        MenuItem miDelWh = new MenuItem("🗑️ Видалити поточний склад");
        mWarehouses.getItems().addAll(miAddWh, miDelWh);

        miAddWh.setOnAction(e -> addWarehouseDialog());
        miDelWh.setOnAction(e -> deleteWarehouseDialog());

        bar.getMenus().addAll(mFile, mFilter, mSort, mSearch, mCurrency, mWarehouses);
        return bar;
    }

    private HBox buildInputPanel() {
        Label title = new Label("Введіть нові дані у таблицю Склад:");

        // === Склад (вибір) ===
        cbSklad = new ComboBox<>(service.getWarehouseNames());
        cbSklad.setPrefWidth(200);
        cbSklad.setValue(service.getCurrentWarehouse());

        cbSklad.setOnAction(e -> {
            String target = cbSklad.getValue();
            if (target != null) {
                service.selectWarehouse(target);
            }
        });

        Button bAddSklad = new Button("➕ Склад");
        Button bDelSklad = new Button("🗑️ Склад");

        bAddSklad.setOnAction(e -> addWarehouseDialog());
        bDelSklad.setOnAction(e -> deleteWarehouseDialog());

        cbGrupa = new ComboBox<>(service.getGroupCatalog());
        cbGrupa.setEditable(false);
        cbGrupa.setPrefWidth(160);

        tbNazva = new TextField();
        tbNazva.setPrefWidth(180);

        tbVyrobnyk = new TextField();
        tbVyrobnyk.setPrefWidth(180);

        tbCina = new TextField();
        tbCina.setPrefWidth(100);

        cbValuta = new ComboBox<>(service.getCurrencyCatalog());
        cbValuta.setPrefWidth(90);
        cbValuta.setValue("UAH");

        tbKilkist = new TextField();
        tbKilkist.setPrefWidth(100);

        Button bAdd = new Button("➕ Додати рядок");
        Button bDelete = new Button("🗑️ Видалити вибране");

        bAdd.setOnAction(e -> {
            try {
                String grupa = cbGrupa.getValue() == null ? "" : cbGrupa.getValue();
                String nazva = tbNazva.getText();
                String vyrobnyk = tbVyrobnyk.getText();
                int kilkist = Integer.parseInt(tbKilkist.getText().trim());
                BigDecimal cina = new BigDecimal(tbCina.getText().trim().replace(",", "."));
                String valuta = cbValuta.getValue() == null ? "UAH" : cbValuta.getValue();

                service.addRow(grupa, nazva, vyrobnyk, kilkist, cina, valuta);

                tbNazva.clear();
                tbVyrobnyk.clear();
                tbCina.clear();
                tbKilkist.clear();
            } catch (Exception ex) {
                alertError("Помилка введення", "Перевір ціну/кількість/валюту. Деталі: " + ex.getMessage());
            }
        });

        bDelete.setOnAction(e -> deleteSelectedRows());

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(6);

        int r = 0;
        grid.add(title, 0, r++, 12, 1);

        // Рядок складів
        grid.add(new Label("Склад"), 0, r);
        grid.add(cbSklad, 1, r);
        grid.add(bAddSklad, 2, r);
        grid.add(bDelSklad, 3, r);

        r++;

        grid.add(new Label("Група"), 0, r);
        grid.add(cbGrupa, 1, r);
        grid.add(new Label("Назва"), 2, r);
        grid.add(tbNazva, 3, r);
        grid.add(new Label("Виробник"), 4, r);
        grid.add(tbVyrobnyk, 5, r);

        r++;
        grid.add(new Label("Ціна"), 0, r);
        grid.add(tbCina, 1, r);
        grid.add(new Label("Валюта"), 2, r);
        grid.add(cbValuta, 3, r);
        grid.add(new Label("Кількість"), 4, r);
        grid.add(tbKilkist, 5, r);
        grid.add(bAdd, 6, r);
        grid.add(bDelete, 7, r);

        HBox box = new HBox(grid);
        box.setPadding(new Insets(10));
        box.setStyle("-fx-background-color: #F3F0D7; -fx-border-color: #C9C6AE; -fx-border-width: 1;");
        return box;
    }

    private TableView<SkladItem> buildMainTable() {
        TableView<SkladItem> tv = new TableView<>();
        tv.setEditable(true);
        tv.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);

        // Контекстне меню (правою кнопкою)
        MenuItem cmDelete = new MenuItem("🗑️ Видалити вибране");
        cmDelete.setOnAction(e -> deleteSelectedRows());
        tv.setContextMenu(new ContextMenu(cmDelete));

        TableColumn<SkladItem, Number> cNpp = new TableColumn<>("№ п/п");
        cNpp.setCellValueFactory(v -> v.getValue().nppProperty());
        cNpp.setPrefWidth(70);

        TableColumn<SkladItem, String> cGrupa = new TableColumn<>("Група");
        cGrupa.setCellValueFactory(v -> v.getValue().grupaProperty());
        cGrupa.setCellFactory(ComboBoxTableCell.forTableColumn(service.getGroupCatalog()));
        cGrupa.setOnEditCommit(ev -> {
            ev.getRowValue().setGrupa(ev.getNewValue());
            service.recalcRow(ev.getRowValue());
        });
        cGrupa.setPrefWidth(150);

        TableColumn<SkladItem, String> cNazva = new TableColumn<>("Назва");
        cNazva.setCellValueFactory(v -> v.getValue().nazvaProperty());
        cNazva.setCellFactory(TextFieldTableCell.forTableColumn());
        cNazva.setOnEditCommit(ev -> ev.getRowValue().setNazva(ev.getNewValue()));
        cNazva.setPrefWidth(220);

        TableColumn<SkladItem, String> cVyrobnyk = new TableColumn<>("Виробник");
        cVyrobnyk.setCellValueFactory(v -> v.getValue().vyrobnykProperty());
        cVyrobnyk.setCellFactory(TextFieldTableCell.forTableColumn());
        cVyrobnyk.setOnEditCommit(ev -> ev.getRowValue().setVyrobnyk(ev.getNewValue()));
        cVyrobnyk.setPrefWidth(220);

        TableColumn<SkladItem, BigDecimal> cCina = new TableColumn<>("Ціна");
        cCina.setCellValueFactory(v -> v.getValue().cinaProperty());
        cCina.setCellFactory(col -> new EditingBigDecimalCell());
        cCina.setOnEditCommit(ev -> {
            ev.getRowValue().setCina(ev.getNewValue());
            service.recalcRow(ev.getRowValue());
        });
        cCina.setPrefWidth(110);

        TableColumn<SkladItem, String> cValuta = new TableColumn<>("Валюта");
        cValuta.setCellValueFactory(v -> v.getValue().valutaProperty());
        cValuta.setCellFactory(ComboBoxTableCell.forTableColumn(service.getCurrencyCatalog()));
        cValuta.setOnEditCommit(ev -> {
            ev.getRowValue().setValuta(ev.getNewValue());
            service.recalcRow(ev.getRowValue());
        });
        cValuta.setPrefWidth(90);

        TableColumn<SkladItem, Number> cKilk = new TableColumn<>("Кількість");
        cKilk.setCellValueFactory(v -> v.getValue().kilkistProperty());
        cKilk.setCellFactory(col -> new EditingIntCell());
        cKilk.setOnEditCommit(ev -> {
            ev.getRowValue().setKilkist(ev.getNewValue().intValue());
            service.recalcRow(ev.getRowValue());
        });
        cKilk.setPrefWidth(110);

        TableColumn<SkladItem, BigDecimal> cVart = new TableColumn<>("Вартість (грн)");
        cVart.setCellValueFactory(v -> v.getValue().vartistUAHProperty());
        cVart.setPrefWidth(150);

        tv.getColumns().addAll(cNpp, cGrupa, cNazva, cVyrobnyk, cCina, cValuta, cKilk, cVart);
        return tv;
    }

    private TableView<SkladSumRow> buildSumTable() {
        TableView<SkladSumRow> tv = new TableView<>();

        TableColumn<SkladSumRow, String> cG = new TableColumn<>("Група");
        cG.setCellValueFactory(v -> v.getValue().grupaProperty());
        cG.setPrefWidth(240);

        TableColumn<SkladSumRow, BigDecimal> cS = new TableColumn<>("Вартість (грн)");
        cS.setCellValueFactory(v -> v.getValue().sumaProperty());
        cS.setPrefWidth(200);

        tv.getColumns().addAll(cG, cS);
        return tv;
    }

    // ===== Друк =====
    private void printTables() {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            alertError("Друк", "PrinterJob не доступний.");
            return;
        }

        boolean ok = job.showPrintDialog(primaryStage);
        if (!ok) return;

        boolean printedMain = job.printPage(table);
        boolean printedSum = job.printPage(sumTable);

        if (printedMain && printedSum) {
            job.endJob();
            alertInfo("Друк", "Надіслано на друк (2 сторінки).");
        } else {
            job.endJob();
            alertError("Друк", "Не вдалося надрукувати всі сторінки.");
        }
    }

    // ===== Склади: діалоги =====
    private void addWarehouseDialog() {
        TextInputDialog d = new TextInputDialog("");
        d.setTitle("Склади");
        d.setHeaderText("Введіть назву нового складу:");
        d.setContentText("Назва складу:");

        d.showAndWait().ifPresent(name -> {
            try {
                service.addWarehouse(name);
                cbSklad.setValue(service.getCurrentWarehouse());
            } catch (Exception ex) {
                alertError("Склади", ex.getMessage());
            }
        });
    }

    private void deleteWarehouseDialog() {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Склади");
        confirm.setHeaderText("Видалити поточний склад?");
        confirm.setContentText("Поточний: " + service.getCurrentWarehouse());

        var res = confirm.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            service.deleteCurrentWarehouse();
            cbSklad.setValue(service.getCurrentWarehouse());
        }
    }

    // ===== Видалення рядків =====
    private void deleteSelectedRows() {
        if (table == null) return;
        List<SkladItem> selected = new ArrayList<>(table.getSelectionModel().getSelectedItems());
        if (selected.isEmpty()) {
            alertInfo("Видалення", "Спочатку виділи один або кілька рядків у таблиці.");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Підтвердження");
        confirm.setHeaderText("Видалити вибрані рядки?");
        confirm.setContentText("Кількість: " + selected.size());
        var res = confirm.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            service.deleteItems(selected);
        }
    }

    // ===== Курси валют =====
    private void editRatesDialog() {
        Map<String, BigDecimal> rates = service.getRatesSnapshot();

        for (String cur : FXCollections.observableArrayList(service.getCurrencyCatalog())) {
            if ("UAH".equalsIgnoreCase(cur)) continue;

            BigDecimal current = rates.getOrDefault(cur, BigDecimal.ONE);

            TextInputDialog d = new TextInputDialog(current.toPlainString());
            d.setTitle("Курси валют");
            d.setHeaderText("Введіть курс: 1 " + cur + " = ? грн");
            d.setContentText("Курс до грн:");

            var opt = d.showAndWait();
            if (opt.isEmpty()) continue;

            try {
                BigDecimal rate = new BigDecimal(opt.get().trim().replace(",", "."));
                service.setRateToUAH(cur, rate);
            } catch (Exception ex) {
                alertError("Помилка", "Невірний курс для " + cur);
            }
        }

        service.recalcAll();
    }

    // ===== Alerts =====
    private void alertInfo(String title, String text) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(text);
        a.showAndWait();
    }

    private void alertError(String title, String text) {
        Alert a = new Alert(Alert.AlertType.ERROR);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(text);
        a.showAndWait();
    }

    // ===== Table edit cells =====
    private static class EditingIntCell extends TableCell<SkladItem, Number> {
        private final TextField tf = new TextField();

        public EditingIntCell() {
            tf.setOnAction(e -> commitHelper());
            tf.focusedProperty().addListener((obs, oldV, newV) -> { if (!newV) commitHelper(); });
        }

        private void commitHelper() {
            try {
                int v = Integer.parseInt(tf.getText().trim());
                commitEdit(v);
            } catch (Exception ex) {
                cancelEdit();
            }
        }

        @Override public void startEdit() {
            super.startEdit();
            if (getItem() == null) return;
            tf.setText(String.valueOf(getItem().intValue()));
            setGraphic(tf);
            setText(null);
        }

        @Override public void cancelEdit() {
            super.cancelEdit();
            setText(getItem() == null ? "" : String.valueOf(getItem().intValue()));
            setGraphic(null);
        }

        @Override protected void updateItem(Number item, boolean empty) {
            super.updateItem(item, empty);
            if (empty) {
                setText(null);
                setGraphic(null);
            } else if (isEditing()) {
                setText(null);
                setGraphic(tf);
            } else {
                setText(item == null ? "" : String.valueOf(item.intValue()));
                setGraphic(null);
            }
        }
    }

    private static class EditingBigDecimalCell extends TableCell<SkladItem, BigDecimal> {
        private final TextField tf = new TextField();

        public EditingBigDecimalCell() {
            tf.setOnAction(e -> commitHelper());
            tf.focusedProperty().addListener((obs, oldV, newV) -> { if (!newV) commitHelper(); });
        }

        private void commitHelper() {
            try {
                BigDecimal v = new BigDecimal(tf.getText().trim().replace(",", "."));
                commitEdit(v);
            } catch (Exception ex) {
                cancelEdit();
            }
        }

        @Override public void startEdit() {
            super.startEdit();
            if (getItem() == null) return;
            tf.setText(getItem().toPlainString());
            setGraphic(tf);
            setText(null);
        }

        @Override public void cancelEdit() {
            super.cancelEdit();
            setText(getItem() == null ? "" : getItem().toPlainString());
            setGraphic(null);
        }

        @Override protected void updateItem(BigDecimal item, boolean empty) {
            super.updateItem(item, empty);
            if (empty) {
                setText(null);
                setGraphic(null);
            } else if (isEditing()) {
                setText(null);
                setGraphic(tf);
            } else {
                setText(item == null ? "" : item.toPlainString());
                setGraphic(null);
            }
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
