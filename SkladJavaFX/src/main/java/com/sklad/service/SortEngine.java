package com.sklad.service;

import com.sklad.model.SkladItem;

import java.math.BigDecimal;
import java.util.Comparator;

public final class SortEngine {
    private SortEngine() {}

    public static Comparator<SkladItem> buildComparator(String criteria) {
        if (criteria == null || criteria.trim().isEmpty()) {
            return Comparator.comparingInt(SkladItem::getNpp);
        }

        String[] parts = criteria.split("\\s*,\\s*");
        Comparator<SkladItem> comp = null;

        for (String part : parts) {
            String p = part.trim();
            if (p.isEmpty()) continue;

            boolean desc = p.toLowerCase().endsWith(" desc");
            boolean asc = p.toLowerCase().endsWith(" asc");
            if (desc) p = p.substring(0, p.length() - 5).trim();
            if (asc) p = p.substring(0, p.length() - 4).trim();

            Comparator<SkladItem> one = comparatorForField(p);
            if (desc) one = one.reversed();

            comp = (comp == null) ? one : comp.thenComparing(one);
        }

        return (comp == null) ? Comparator.comparingInt(SkladItem::getNpp) : comp;
    }

    private static Comparator<SkladItem> comparatorForField(String field) {
        if (field.equalsIgnoreCase("№") || field.equalsIgnoreCase("№ п/п") || field.equalsIgnoreCase("N_пп")) {
            return Comparator.comparingInt(SkladItem::getNpp);
        }
        if (field.equalsIgnoreCase("Група")) {
            return Comparator.comparing(SkladItem::getGrupa, Comparator.nullsFirst(String::compareTo));
        }
        if (field.equalsIgnoreCase("Назва")) {
            return Comparator.comparing(SkladItem::getNazva, Comparator.nullsFirst(String::compareTo));
        }
        if (field.equalsIgnoreCase("Виробник")) {
            return Comparator.comparing(SkladItem::getVyrobnyk, Comparator.nullsFirst(String::compareTo));
        }
        if (field.equalsIgnoreCase("Валюта")) {
            return Comparator.comparing(SkladItem::getValuta, Comparator.nullsFirst(String::compareTo));
        }
        if (field.equalsIgnoreCase("Кількість")) {
            return Comparator.comparingInt(SkladItem::getKilkist);
        }
        if (field.equalsIgnoreCase("Ціна")) {
            return Comparator.comparing(SkladItem::getCina, Comparator.nullsFirst(BigDecimal::compareTo));
        }
        if (field.equalsIgnoreCase("Вартість")) {
            return Comparator.comparing(SkladItem::getVartistUAH, Comparator.nullsFirst(BigDecimal::compareTo));
        }
        throw new IllegalArgumentException("Невідоме поле сортування: " + field);
    }
}
