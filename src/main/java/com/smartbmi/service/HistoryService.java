package com.smartbmi.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure Java service that filters, sorts, and computes KPI summary metrics
 * for saved BMI history records sent from the browser's LocalStorage.
 */
public final class HistoryService {

    public Map<String, Object> analyze(
            List<Map<String, Object>> records,
            String query,
            String ageGroupFilter,
            String categoryFilter,
            String sortOrder
    ) {
        List<Map<String, Object>> all = records == null ? List.of() : records;
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String ageFilter = ageGroupFilter == null ? "all" : ageGroupFilter.trim();
        String catFilter = categoryFilter == null ? "all" : categoryFilter.trim();
        String sort = sortOrder == null ? "newest" : sortOrder.trim();

        List<Map<String, Object>> filtered = new ArrayList<>();
        for (Map<String, Object> rec : all) {
            String recAgeGroup = stringVal(rec.get("ageGroup"));
            String recCatCode = stringVal(rec.get("categoryCode"));

            if ("ADULT".equals(ageFilter) && !"ADULT".equals(recAgeGroup)) {
                continue;
            }
            if ("MINOR".equals(ageFilter) && "ADULT".equals(recAgeGroup)) {
                continue;
            }
            if (!"all".equals(catFilter) && !catFilter.equals(recCatCode)) {
                continue;
            }
            if (!q.isEmpty()) {
                String hay = (
                        stringVal(rec.get("categoryLabel")) + " " +
                        stringVal(rec.get("note")) + " " +
                        stringVal(rec.get("bmi")) + " " +
                        stringVal(rec.get("recordedDate")) + " " +
                        stringVal(rec.get("sexLabel"))
                ).toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) {
                    continue;
                }
            }
            filtered.add(rec);
        }

        Comparator<Map<String, Object>> byDateAsc = Comparator
                .comparing((Map<String, Object> r) -> dateKey(r))
                .thenComparing(r -> stringVal(r.get("savedAt")));

        switch (sort) {
            case "oldest" -> filtered.sort(byDateAsc);
            case "bmi-desc" -> filtered.sort((a, b) -> Double.compare(doubleVal(b.get("bmi")), doubleVal(a.get("bmi"))));
            case "bmi-asc" -> filtered.sort((a, b) -> Double.compare(doubleVal(a.get("bmi")), doubleVal(b.get("bmi"))));
            default -> filtered.sort(byDateAsc.reversed());
        }

        List<Map<String, Object>> chronologicalFiltered = new ArrayList<>(filtered);
        chronologicalFiltered.sort(byDateAsc);

        List<Map<String, Object>> chronologicalAll = new ArrayList<>(all);
        chronologicalAll.sort(byDateAsc);

        Map<String, Object> kpis = new LinkedHashMap<>();
        kpis.put("totalCount", all.size());
        if (chronologicalAll.isEmpty()) {
            kpis.put("latestBmi", null);
            kpis.put("latestCategoryLabel", null);
            kpis.put("latestCategoryColorKey", "neutral");
            kpis.put("weightDeltaText", "—");
        } else {
            Map<String, Object> first = chronologicalAll.get(0);
            Map<String, Object> latest = chronologicalAll.get(chronologicalAll.size() - 1);
            kpis.put("latestBmi", UnitConverter.round(doubleVal(latest.get("bmi")), 1));
            kpis.put("latestCategoryLabel", stringVal(latest.get("categoryLabel")));
            kpis.put("latestCategoryColorKey", stringVal(latest.get("categoryColorKey")));
            if (chronologicalAll.size() < 2) {
                kpis.put("weightDeltaText", "0.0 kg (1 entry)");
            } else {
                double delta = doubleVal(latest.get("normalizedWeightKg")) - doubleVal(first.get("normalizedWeightKg"));
                String sign = delta > 0 ? "+" : "";
                kpis.put("weightDeltaText", String.format(Locale.US, "%s%.1f kg", sign, delta));
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("kpis", kpis);
        result.put("filtered", filtered);
        result.put("chronological", chronologicalFiltered);
        return result;
    }

    private static String dateKey(Map<String, Object> rec) {
        String d = stringVal(rec.get("recordedDate"));
        if (!d.isEmpty()) {
            return d;
        }
        String saved = stringVal(rec.get("savedAt"));
        return saved.length() >= 10 ? saved.substring(0, 10) : saved;
    }

    private static String stringVal(Object obj) {
        return obj == null ? "" : String.valueOf(obj);
    }

    private static double doubleVal(Object obj) {
        if (obj instanceof Number n) {
            return n.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(obj));
        } catch (Exception ignored) {
            return 0.0;
        }
    }
}
