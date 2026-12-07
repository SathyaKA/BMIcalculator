package com.smartbmi.api;

import com.smartbmi.model.BmiRequest;
import com.smartbmi.model.BmiResult;
import com.smartbmi.model.HeightUnit;
import com.smartbmi.model.Sex;
import com.smartbmi.model.ValidationException;
import com.smartbmi.model.WeightUnit;
import com.smartbmi.service.BmiCalculator;
import com.smartbmi.service.HistoryService;
import com.smartbmi.service.UnitConverter;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * REST API handler exposing {@code POST /api/bmi/calculate}, {@code POST /api/bmi/convert},
 * {@code POST /api/history/analyze}, and {@code GET /api/health}.
 */
public final class BmiHttpHandler implements HttpHandler {
    private static final int MAX_BODY_BYTES = 256 * 1024;
    private final BmiCalculator calculator;
    private final HistoryService historyService;

    public BmiHttpHandler(BmiCalculator calculator, HistoryService historyService) {
        this.calculator = Objects.requireNonNull(calculator, "calculator must not be null");
        this.historyService = Objects.requireNonNull(historyService, "historyService must not be null");
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        addCorsHeaders(exchange.getResponseHeaders());

        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        if ("OPTIONS".equalsIgnoreCase(method)) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return;
        }

        if ("/api/health".equals(path)) {
            if (!"GET".equalsIgnoreCase(method)) {
                sendError(exchange, 405, "Method not allowed. Use GET for /api/health.", Map.of());
                return;
            }
            Map<String, Object> health = new LinkedHashMap<>();
            health.put("status", "ok");
            health.put("service", "Smart BMI Calculator API");
            sendJson(exchange, 200, health);
            return;
        }

        if ("/api/bmi/calculate".equals(path)) {
            if (!"POST".equalsIgnoreCase(method)) {
                sendError(exchange, 405, "Method not allowed. Use POST for /api/bmi/calculate.", Map.of());
                return;
            }
            handleCalculate(exchange);
            return;
        }

        if ("/api/bmi/convert".equals(path)) {
            if (!"POST".equalsIgnoreCase(method)) {
                sendError(exchange, 405, "Method not allowed. Use POST for /api/bmi/convert.", Map.of());
                return;
            }
            handleConvert(exchange);
            return;
        }

        if ("/api/history/analyze".equals(path)) {
            if (!"POST".equalsIgnoreCase(method)) {
                sendError(exchange, 405, "Method not allowed. Use POST for /api/history/analyze.", Map.of());
                return;
            }
            handleHistoryAnalyze(exchange);
            return;
        }

        sendError(exchange, 404, "API endpoint not found.", Map.of());
    }

    @SuppressWarnings("unchecked")
    private void handleHistoryAnalyze(HttpExchange exchange) throws IOException {
        try {
            String body = readBody(exchange.getRequestBody());
            Map<String, Object> json = JsonCodec.parseObject(body);
            Object rawRecords = json.get("records");
            List<Map<String, Object>> records = rawRecords instanceof List<?> list
                    ? (List<Map<String, Object>>) (List<?>) list
                    : List.of();
            String query = json.get("query") == null ? "" : String.valueOf(json.get("query"));
            String ageGroup = json.get("ageGroup") == null ? "all" : String.valueOf(json.get("ageGroup"));
            String category = json.get("category") == null ? "all" : String.valueOf(json.get("category"));
            String sort = json.get("sort") == null ? "newest" : String.valueOf(json.get("sort"));

            Map<String, Object> analysis = historyService.analyze(records, query, ageGroup, category, sort);
            sendJson(exchange, 200, analysis);
        } catch (IllegalArgumentException ex) {
            sendError(exchange, 400, ex.getMessage(), Map.of());
        } catch (Exception ex) {
            sendError(exchange, 500, "Failed to analyze history records.", Map.of());
        }
    }

    private void handleConvert(HttpExchange exchange) throws IOException {
        try {
            String body = readBody(exchange.getRequestBody());
            Map<String, Object> json = JsonCodec.parseObject(body);
            Map<String, String> parseErrors = new LinkedHashMap<>();

            Double heightPrimary = parseDouble(json.get("heightPrimary"), "heightPrimary", parseErrors);
            Double heightInches = parseDouble(json.get("heightInches"), "heightInches", parseErrors);
            Double weightValue = parseDouble(json.get("weightValue"), "weightValue", parseErrors);

            HeightUnit fromHeightUnit = json.get("fromHeightUnit") != null
                    ? HeightUnit.fromString(String.valueOf(json.get("fromHeightUnit")))
                    : null;
            HeightUnit toHeightUnit = json.get("toHeightUnit") != null
                    ? HeightUnit.fromString(String.valueOf(json.get("toHeightUnit")))
                    : fromHeightUnit;

            WeightUnit fromWeightUnit = json.get("fromWeightUnit") != null
                    ? WeightUnit.fromString(String.valueOf(json.get("fromWeightUnit")))
                    : null;
            WeightUnit toWeightUnit = json.get("toWeightUnit") != null
                    ? WeightUnit.fromString(String.valueOf(json.get("toWeightUnit")))
                    : fromWeightUnit;

            Map<String, Object> resp = new LinkedHashMap<>();

            if (fromHeightUnit != null && heightPrimary != null && Double.isFinite(heightPrimary) && heightPrimary >= 0) {
                double metres = UnitConverter.toMetres(heightPrimary, heightInches, fromHeightUnit);
                if (metres > 0) {
                    resp.put("normalizedHeightM", UnitConverter.round(metres, 4));
                    resp.put("normalizedHeightCm", UnitConverter.round(metres * UnitConverter.CENTIMETRES_PER_METRE, 1));
                    double[] target = UnitConverter.fromMetres(metres, toHeightUnit);
                    resp.put("convertedHeightPrimary", target[0]);
                    resp.put("convertedHeightInches", target[1]);
                }
            }

            if (fromWeightUnit != null && weightValue != null && Double.isFinite(weightValue) && weightValue > 0) {
                double kg = UnitConverter.toKilograms(weightValue, fromWeightUnit);
                resp.put("normalizedWeightKg", UnitConverter.round(kg, 2));
                double targetWeight = UnitConverter.fromKilograms(kg, toWeightUnit);
                int decimals = toWeightUnit == WeightUnit.GRAMS ? 0 : 1;
                resp.put("convertedWeightValue", UnitConverter.round(targetWeight, decimals));
            }

            sendJson(exchange, 200, resp);
        } catch (IllegalArgumentException ex) {
            sendError(exchange, 400, ex.getMessage(), Map.of());
        } catch (Exception ex) {
            sendError(exchange, 500, "Failed to convert units.", Map.of());
        }
    }

    private void handleCalculate(HttpExchange exchange) throws IOException {
        try {
            String body = readBody(exchange.getRequestBody());
            Map<String, Object> json = JsonCodec.parseObject(body);
            BmiRequest request = mapRequest(json);
            BmiResult result = calculator.calculate(request);
            sendJson(exchange, 200, JsonCodec.toMap(result));
        } catch (ValidationException ex) {
            sendError(exchange, 400, ex.getMessage(), ex.getFieldErrors());
        } catch (IllegalArgumentException ex) {
            sendError(exchange, 400, ex.getMessage(), Map.of());
        } catch (Exception ex) {
            sendError(exchange, 500, "An unexpected server error occurred while calculating BMI.", Map.of());
        }
    }

    private static BmiRequest mapRequest(Map<String, Object> json) {
        Map<String, String> parseErrors = new LinkedHashMap<>();

        Integer ageYears = parseInteger(json.get("ageYears"), "ageYears", parseErrors);
        Integer ageMonths = parseInteger(json.get("ageMonths"), "ageMonths", parseErrors);
        Double heightPrimary = parseDouble(json.get("heightPrimary"), "heightPrimary", parseErrors);
        Double heightInches = parseDouble(json.get("heightInches"), "heightInches", parseErrors);
        Double weightValue = parseDouble(json.get("weightValue"), "weightValue", parseErrors);

        Sex sex = Sex.NOT_SPECIFIED;
        if (json.get("sex") != null) {
            try {
                sex = Sex.fromString(String.valueOf(json.get("sex")));
            } catch (IllegalArgumentException ex) {
                parseErrors.put("sex", ex.getMessage());
            }
        }

        HeightUnit heightUnit = null;
        if (json.get("heightUnit") != null) {
            try {
                heightUnit = HeightUnit.fromString(String.valueOf(json.get("heightUnit")));
            } catch (IllegalArgumentException ex) {
                parseErrors.put("heightUnit", ex.getMessage());
            }
        }

        WeightUnit weightUnit = null;
        if (json.get("weightUnit") != null) {
            try {
                weightUnit = WeightUnit.fromString(String.valueOf(json.get("weightUnit")));
            } catch (IllegalArgumentException ex) {
                parseErrors.put("weightUnit", ex.getMessage());
            }
        }

        if (!parseErrors.isEmpty()) {
            throw new ValidationException(parseErrors.values().iterator().next(), parseErrors);
        }

        return new BmiRequest(
                ageYears,
                ageMonths,
                sex,
                heightPrimary,
                heightInches,
                heightUnit,
                weightValue,
                weightUnit
        );
    }

    private static Integer parseInteger(Object raw, String field, Map<String, String> errors) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Integer i) {
            return i;
        }
        if (raw instanceof Long l) {
            return l.intValue();
        }
        if (raw instanceof Double d) {
            if (!Double.isFinite(d) || d != Math.floor(d)) {
                errors.put(field, "Please enter a whole number.");
                return null;
            }
            return d.intValue();
        }
        String str = String.valueOf(raw).trim();
        if (str.isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(str);
        } catch (NumberFormatException ex) {
            errors.put(field, "Please enter a valid whole number.");
            return null;
        }
    }

    private static Double parseDouble(Object raw, String field, Map<String, String> errors) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number n) {
            return n.doubleValue();
        }
        String str = String.valueOf(raw).trim();
        if (str.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(str);
        } catch (NumberFormatException ex) {
            errors.put(field, "Please enter a valid number.");
            return null;
        }
    }

    private static String readBody(InputStream stream) throws IOException {
        byte[] bytes = stream.readNBytes(MAX_BODY_BYTES + 1);
        if (bytes.length > MAX_BODY_BYTES) {
            throw new IllegalArgumentException("Request body exceeds maximum allowed size.");
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void addCorsHeaders(Headers headers) {
        headers.set("Access-Control-Allow-Origin", "*");
        headers.set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        headers.set("Access-Control-Allow-Headers", "Content-Type");
        headers.set("Cache-Control", "no-store");
    }

    private static void sendError(HttpExchange exchange, int status, String message, Map<String, String> fieldErrors)
            throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("error", message);
        payload.put("fieldErrors", fieldErrors);
        sendJson(exchange, status, payload);
    }

    private static void sendJson(HttpExchange exchange, int status, Map<String, Object> payload) throws IOException {
        byte[] bytes = JsonCodec.toJson(payload).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
