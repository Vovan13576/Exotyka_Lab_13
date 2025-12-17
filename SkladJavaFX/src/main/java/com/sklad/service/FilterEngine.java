package com.sklad.service;

import com.sklad.model.SkladItem;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class FilterEngine {
    private FilterEngine() {}

    public static Predicate<SkladItem> buildPredicate(String criteria) {
        if (criteria == null || criteria.trim().isEmpty()) return item -> true;

        String[] orParts = criteria.split("\\s*\\|\\s*");
        Predicate<SkladItem> orPredicate = item -> false;

        for (String orPart : orParts) {
            String[] andParts = orPart.split("\\s*&\\s*");
            Predicate<SkladItem> andPredicate = item -> true;

            for (String cond : andParts) {
                Predicate<SkladItem> one = parseOne(cond.trim());
                andPredicate = andPredicate.and(one);
            }
            orPredicate = orPredicate.or(andPredicate);
        }

        return orPredicate;
    }

    private static Predicate<SkladItem> parseOne(String cond) {
        if (cond.isEmpty()) return item -> true;

        Pattern containsP = Pattern.compile("^(.*?)\\s+contains\\s+(.*)$", Pattern.CASE_INSENSITIVE);
        Matcher mc = containsP.matcher(cond);
        if (mc.find()) {
            String field = mc.group(1).trim();
            String value = stripQuotes(mc.group(2).trim());
            return item -> getFieldAsString(item, field).toLowerCase(Locale.ROOT)
                    .contains(value.toLowerCase(Locale.ROOT));
        }

        Pattern p = Pattern.compile("^(.*?)\\s*(<=|>=|!=|=|<|>)\\s*(.*?)$");
        Matcher m = p.matcher(cond);
        if (!m.find()) throw new IllegalArgumentException("Невірна умова: " + cond);

        String field = m.group(1).trim();
        String op = m.group(2).trim();
        String raw = m.group(3).trim();

        if (isStringField(field)) {
            String value = stripQuotes(raw);
            return item -> compareStrings(getFieldAsString(item, field), op, value);
        }

        BigDecimal value = new BigDecimal(stripQuotes(raw).replace(",", "."));
        return item -> compareNumbers(getFieldAsNumber(item, field), op, value);
    }

    private static boolean isStringField(String field) {
        String f = field.trim();
        return f.equalsIgnoreCase("Група")
                || f.equalsIgnoreCase("Назва")
                || f.equalsIgnoreCase("Виробник")
                || f.equalsIgnoreCase("Валюта");
    }

    private static String getFieldAsString(SkladItem item, String field) {
        String f = field.trim();
        if (f.equalsIgnoreCase("Група")) return item.getGrupa();
        if (f.equalsIgnoreCase("Назва")) return item.getNazva();
        if (f.equalsIgnoreCase("Виробник")) return item.getVyrobnyk();
        if (f.equalsIgnoreCase("Валюта")) return item.getValuta();
        return "";
    }

    private static BigDecimal getFieldAsNumber(SkladItem item, String field) {
        String f = field.trim();
        if (f.equalsIgnoreCase("Кількість")) return BigDecimal.valueOf(item.getKilkist());
        if (f.equalsIgnoreCase("Ціна")) return item.getCina();                // ціна у вибраній валюті
        if (f.equalsIgnoreCase("Вартість")) return item.getVartistUAH();      // вартість у гривні
        throw new IllegalArgumentException("Невідоме числове поле: " + field);
    }

    private static boolean compareStrings(String a, String op, String b) {
        a = (a == null) ? "" : a;
        b = (b == null) ? "" : b;

        return switch (op) {
            case "=" -> a.equalsIgnoreCase(b);
            case "!=" -> !a.equalsIgnoreCase(b);
            default -> throw new IllegalArgumentException("Оператор для тексту не підтримується: " + op);
        };
    }

    private static boolean compareNumbers(BigDecimal a, String op, BigDecimal b) {
        a = (a == null) ? BigDecimal.ZERO : a;
        b = (b == null) ? BigDecimal.ZERO : b;

        int cmp = a.compareTo(b);
        return switch (op) {
            case "=" -> cmp == 0;
            case "!=" -> cmp != 0;
            case "<" -> cmp < 0;
            case "<=" -> cmp <= 0;
            case ">" -> cmp > 0;
            case ">=" -> cmp >= 0;
            default -> throw new IllegalArgumentException("Невідомий оператор: " + op);
        };
    }

    private static String stripQuotes(String s) {
        if (s == null) return "";
        s = s.trim();
        if ((s.startsWith("'") && s.endsWith("'")) || (s.startsWith("\"") && s.endsWith("\""))) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }
}
