package com.smartbmi;

import com.smartbmi.api.BmiHttpHandler;
import com.smartbmi.api.FrontendScriptHandler;
import com.smartbmi.api.JsonCodec;
import com.smartbmi.api.StaticFileHandler;
import com.smartbmi.model.AgeGroup;
import com.smartbmi.model.BmiCategory;
import com.smartbmi.model.BmiRequest;
import com.smartbmi.model.BmiResult;
import com.smartbmi.model.HeightUnit;
import com.smartbmi.model.Sex;
import com.smartbmi.model.ValidationException;
import com.smartbmi.model.WeightUnit;
import com.smartbmi.service.BmiCalculator;
import com.smartbmi.service.HistoryService;
import com.smartbmi.service.InputValidator;
import com.smartbmi.service.UnitConverter;
import com.smartbmi.service.WhoBmiForAgeService;
import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

/**
 * Self-contained Java test suite verifying unit conversions, adult boundaries,
 * input validation, WHO LMS calculations, and live HttpServer REST endpoints.
 */
public final class BmiTestRunner {
    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        WhoBmiForAgeService whoService = new WhoBmiForAgeService();
        InputValidator validator = new InputValidator();
        BmiCalculator calculator = new BmiCalculator(validator, whoService);

        testWhoDatasetsLoaded(whoService);
        testUnitConversions();
        testAdultBmiAndBoundaries(calculator);
        testImperialAdultCalculation(calculator);
        testValidationErrors(calculator);
        testWhoChild5To19MedianAndCutoffs(calculator);
        testWhoChild0To5RiskOfOverweightAndAdjustedZ(calculator);
        testWhoLateAdolescent19GapTransparency(calculator);
        testLiveHttpApiAndStaticServing(calculator);

        System.out.printf("%nALL %d JAVA TEST SUITES PASSED SUCCESSFULLY.%n", passed);
    }

    private static void testWhoDatasetsLoaded(WhoBmiForAgeService who) {
        assertTrue(who.getUnder5EntryCount() >= 3650, "Expected >= 3650 WHO 0-5y entries, got " + who.getUnder5EntryCount());
        assertTrue(who.getFiveTo19EntryCount() >= 338, "Expected >= 338 WHO 5-19y entries, got " + who.getFiveTo19EntryCount());
        pass("WHO LMS reference datasets loaded");
    }

    private static void testUnitConversions() {
        assertApprox(70.0, UnitConverter.toKilograms(70000.0, WeightUnit.GRAMS), 1e-6, "g -> kg");
        assertApprox(68.0388555, UnitConverter.toKilograms(150.0, WeightUnit.POUNDS), 1e-5, "lb -> kg");
        assertApprox(1.75, UnitConverter.toMetres(175.0, null, HeightUnit.CENTIMETRES), 1e-6, "cm -> m");
        assertApprox(1.778, UnitConverter.toMetres(5.0, 10.0, HeightUnit.FEET_INCHES), 1e-6, "5ft 10in -> m");
        assertApprox(1.8288, UnitConverter.toMetres(6.0, null, HeightUnit.FEET), 1e-6, "6ft -> m");
        assertApprox(1.524, UnitConverter.toMetres(60.0, null, HeightUnit.INCHES), 1e-6, "60in -> m");
        pass("UnitConverter metric and imperial normalizations");
    }

    private static void testAdultBmiAndBoundaries(BmiCalculator calc) {
        // 1.75m -> h^2 = 3.0625
        BmiResult underweight = calc.calculate(new BmiRequest(25, 0, Sex.NOT_SPECIFIED, 1.75, null, HeightUnit.METRES, 56.6, WeightUnit.KILOGRAMS));
        assertEquals(BmiCategory.UNDERWEIGHT, underweight.getCategory(), "18.48 -> Underweight");
        assertEquals(AgeGroup.ADULT, underweight.getAgeGroup(), "25y -> ADULT");

        BmiResult normalLower = calc.calculate(new BmiRequest(25, 0, Sex.MALE, 1.75, null, HeightUnit.METRES, 56.66, WeightUnit.KILOGRAMS));
        assertEquals(BmiCategory.NORMAL, normalLower.getCategory(), "18.50 -> Normal");
        assertApprox(56.7, normalLower.getHealthyWeightMinKg(), 0.1, "Healthy min kg for 1.75m");
        assertApprox(76.3, normalLower.getHealthyWeightMaxKg(), 0.1, "Healthy max kg for 1.75m");

        BmiResult normalUpper = calc.calculate(new BmiRequest(30, 0, Sex.FEMALE, 175.0, null, HeightUnit.CENTIMETRES, 76.5, WeightUnit.KILOGRAMS));
        assertEquals(BmiCategory.NORMAL, normalUpper.getCategory(), "24.98 -> Normal");

        BmiResult overweight = calc.calculate(new BmiRequest(30, 0, Sex.FEMALE, 175.0, null, HeightUnit.CENTIMETRES, 76.6, WeightUnit.KILOGRAMS));
        assertEquals(BmiCategory.OVERWEIGHT, overweight.getCategory(), "25.01 -> Overweight");

        BmiResult obesity = calc.calculate(new BmiRequest(40, 0, Sex.MALE, 175.0, null, HeightUnit.CENTIMETRES, 91.9, WeightUnit.KILOGRAMS));
        assertEquals(BmiCategory.OBESITY, obesity.getCategory(), "30.01 -> Obesity");
        pass("Adult BMI formula, boundary transitions, and healthy weight range");
    }

    private static void testImperialAdultCalculation(BmiCalculator calc) {
        // 5 ft 9 in (1.7526 m), 154.32 lb (~70 kg) -> BMI ~22.8
        BmiResult res = calc.calculate(new BmiRequest(28, 0, Sex.MALE, 5.0, 9.0, HeightUnit.FEET_INCHES, 154.32, WeightUnit.POUNDS));
        assertApprox(22.8, res.getBmi(), 0.15, "Imperial 5ft 9in 154.32lb BMI");
        assertEquals(BmiCategory.NORMAL, res.getCategory(), "Imperial normal category");
        pass("Imperial ft/in and lb calculation");
    }

    private static void testValidationErrors(BmiCalculator calc) {
        assertThrowsValidation(() -> calc.calculate(new BmiRequest(null, 0, Sex.MALE, 170.0, null, HeightUnit.CENTIMETRES, 65.0, WeightUnit.KILOGRAMS)), "ageYears");
        assertThrowsValidation(() -> calc.calculate(new BmiRequest(-1, 0, Sex.MALE, 170.0, null, HeightUnit.CENTIMETRES, 65.0, WeightUnit.KILOGRAMS)), "ageYears");
        assertThrowsValidation(() -> calc.calculate(new BmiRequest(25, 0, Sex.MALE, -170.0, null, HeightUnit.CENTIMETRES, 65.0, WeightUnit.KILOGRAMS)), "heightPrimary");
        assertThrowsValidation(() -> calc.calculate(new BmiRequest(25, 0, Sex.MALE, 170.0, null, HeightUnit.CENTIMETRES, 0.0, WeightUnit.KILOGRAMS)), "weightValue");
        assertThrowsValidation(() -> calc.calculate(new BmiRequest(25, 0, Sex.MALE, 350.0, null, HeightUnit.CENTIMETRES, 65.0, WeightUnit.KILOGRAMS)), "heightPrimary");
        assertThrowsValidation(() -> calc.calculate(new BmiRequest(25, 0, Sex.MALE, 170.0, null, HeightUnit.CENTIMETRES, 600.0, WeightUnit.KILOGRAMS)), "weightValue");
        assertThrowsValidation(() -> calc.calculate(new BmiRequest(25, 0, Sex.MALE, 5.0, 12.0, HeightUnit.FEET_INCHES, 65.0, WeightUnit.KILOGRAMS)), "heightInches");
        assertThrowsValidation(() -> calc.calculate(new BmiRequest(12, 0, Sex.NOT_SPECIFIED, 150.0, null, HeightUnit.CENTIMETRES, 40.0, WeightUnit.KILOGRAMS)), "sex");
        pass("InputValidator rejects empty, negative, out-of-range, and missing-sex minor inputs");
    }

    private static void testWhoChild5To19MedianAndCutoffs(BmiCalculator calc) {
        // WHO 2007 boy at 120 months (10y 0m): L=-1.8721, M=16.4433, S=0.11675 -> weight = 16.4433 * 1.4^2 = 32.2289 kg at 140cm gives z ~ 0.00
        BmiResult medianBoy = calc.calculate(new BmiRequest(10, 0, Sex.MALE, 140.0, null, HeightUnit.CENTIMETRES, 32.23, WeightUnit.KILOGRAMS));
        assertEquals(AgeGroup.CHILD_5_TO_19, medianBoy.getAgeGroup(), "10y -> CHILD_5_TO_19");
        assertTrue(medianBoy.isWhoDataAvailable(), "WHO data available at 10y");
        assertApprox(0.0, medianBoy.getWhoZScore(), 0.03, "10y median boy z-score ~ 0");
        assertApprox(50.0, medianBoy.getWhoPercentile(), 1.5, "10y median boy percentile ~ 50");
        assertEquals(BmiCategory.WHO_NORMAL, medianBoy.getCategory(), "10y median -> WHO_NORMAL");

        // High BMI at 10y -> WHO_OBESITY
        BmiResult highBoy = calc.calculate(new BmiRequest(10, 0, Sex.MALE, 140.0, null, HeightUnit.CENTIMETRES, 46.0, WeightUnit.KILOGRAMS));
        assertEquals(BmiCategory.WHO_OBESITY, highBoy.getCategory(), "10y BMI 23.5 -> WHO_OBESITY");
        pass("WHO 5–19y LMS median, percentile, and obesity classification");
    }

    private static void testWhoChild0To5RiskOfOverweightAndAdjustedZ(BmiCalculator calc) {
        // 2y 0m (24 months = 731 days) girl: let's test normal vs risk of overweight vs adjusted > +3 SD
        BmiResult normalToddler = calc.calculate(new BmiRequest(2, 0, Sex.FEMALE, 86.0, null, HeightUnit.CENTIMETRES, 11.6, WeightUnit.KILOGRAMS));
        assertEquals(AgeGroup.CHILD_0_TO_5, normalToddler.getAgeGroup(), "2y -> CHILD_0_TO_5");
        assertEquals(BmiCategory.WHO_NORMAL, normalToddler.getCategory(), "2y BMI ~15.7 -> WHO_NORMAL");

        BmiResult riskToddler = calc.calculate(new BmiRequest(2, 0, Sex.FEMALE, 86.0, null, HeightUnit.CENTIMETRES, 13.0, WeightUnit.KILOGRAMS));
        assertEquals(BmiCategory.WHO_RISK_OF_OVERWEIGHT, riskToddler.getCategory(), "2y BMI ~17.6 -> WHO_RISK_OF_OVERWEIGHT");

        BmiResult extremeToddler = calc.calculate(new BmiRequest(2, 0, Sex.FEMALE, 86.0, null, HeightUnit.CENTIMETRES, 18.0, WeightUnit.KILOGRAMS));
        assertTrue(extremeToddler.getWhoZScore() > 3.0, "Adjusted LMS z-score > 3 for high BMI");
        assertEquals(BmiCategory.WHO_OBESITY, extremeToddler.getCategory(), "2y > +3 SD -> WHO_OBESITY");
        pass("WHO 0–5y daily LMS, Risk of Overweight band, and adjusted |z| > 3 formula");
    }

    private static void testWhoLateAdolescent19GapTransparency(BmiCalculator calc) {
        BmiResult gap = calc.calculate(new BmiRequest(19, 6, Sex.FEMALE, 165.0, null, HeightUnit.CENTIMETRES, 60.0, WeightUnit.KILOGRAMS));
        assertEquals(AgeGroup.ADOLESCENT_19_GAP, gap.getAgeGroup(), "19y 6m -> ADOLESCENT_19_GAP");
        assertTrue(!gap.isWhoDataAvailable(), "WHO data must not be fabricated past 228 months");
        assertEquals(BmiCategory.WHO_INTERPRETATION_UNAVAILABLE, gap.getCategory(), "Transparent unavailable category");
        assertTrue(gap.getWhoZScore() == null, "No fabricated z-score");
        assertApprox(22.0, gap.getBmi(), 0.1, "Raw BMI still computed accurately");
        pass("Transparent handling of 19y 1m – 19y 11m without fabricating WHO or adult cutoffs");
    }

    private static void testLiveHttpApiAndStaticServing(BmiCalculator calc) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/", new BmiHttpHandler(calc, new HistoryService()));
        server.createContext("/js/", new FrontendScriptHandler());
        server.createContext("/", new StaticFileHandler());
        server.start();

        try {
            int port = server.getAddress().getPort();
            HttpClient client = HttpClient.newHttpClient();

            HttpResponse<String> homeResp = client.send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/")).GET().build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, homeResp.statusCode(), "GET / returns 200");
            assertTrue(homeResp.body().contains("Smart BMI"), "Home HTML contains Smart BMI");

            String jsonReq = "{\"ageYears\":25,\"ageMonths\":0,\"sex\":\"male\",\"heightPrimary\":180,\"heightUnit\":\"cm\",\"weightValue\":75,\"weightUnit\":\"kg\"}";
            HttpResponse<String> apiResp = client.send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/bmi/calculate"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(jsonReq))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, apiResp.statusCode(), "POST /api/bmi/calculate returns 200");
            Map<String, Object> parsed = JsonCodec.parseObject(apiResp.body());
            assertApprox(23.1, ((Number) parsed.get("bmi")).doubleValue(), 0.1, "API BMI ~23.1");
            assertEquals("NORMAL", parsed.get("categoryCode"), "API category NORMAL");
            assertTrue(parsed.get("gaugeAngleDeg") instanceof Number, "API returns gaugeAngleDeg");
            assertTrue(parsed.get("healthyWeightMinPreferred") instanceof Number, "API returns healthyWeightMinPreferred");

            String convertReq = "{\"heightPrimary\":175,\"fromHeightUnit\":\"cm\",\"toHeightUnit\":\"ft_in\",\"weightValue\":70,\"fromWeightUnit\":\"kg\",\"toWeightUnit\":\"lb\"}";
            HttpResponse<String> convResp = client.send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/bmi/convert"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(convertReq))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, convResp.statusCode(), "POST /api/bmi/convert returns 200");
            Map<String, Object> convParsed = JsonCodec.parseObject(convResp.body());
            assertApprox(5.0, ((Number) convParsed.get("convertedHeightPrimary")).doubleValue(), 0.01, "175cm -> 5 ft");
            assertApprox(8.9, ((Number) convParsed.get("convertedHeightInches")).doubleValue(), 0.1, "175cm -> 8.9 in");
            assertApprox(154.3, ((Number) convParsed.get("convertedWeightValue")).doubleValue(), 0.2, "70kg -> 154.3 lb");

            String badReq = "{\"ageYears\":12,\"ageMonths\":0,\"sex\":\"unspecified\",\"heightPrimary\":150,\"heightUnit\":\"cm\",\"weightValue\":-5,\"weightUnit\":\"kg\"}";
            HttpResponse<String> badResp = client.send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/bmi/calculate"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(badReq))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(400, badResp.statusCode(), "Invalid payload returns 400");
            Map<String, Object> badParsed = JsonCodec.parseObject(badResp.body());
            assertTrue(badParsed.get("fieldErrors") instanceof Map<?, ?>, "400 response contains fieldErrors");

            String histReq = "{\"records\":[{\"ageGroup\":\"ADULT\",\"categoryCode\":\"NORMAL\",\"categoryLabel\":\"Normal Weight\",\"categoryColorKey\":\"normal\",\"bmi\":22.0,\"normalizedWeightKg\":68.0,\"recordedDate\":\"2026-12-01\"},{\"ageGroup\":\"ADULT\",\"categoryCode\":\"NORMAL\",\"categoryLabel\":\"Normal Weight\",\"categoryColorKey\":\"normal\",\"bmi\":22.6,\"normalizedWeightKg\":70.0,\"recordedDate\":\"2026-12-07\"}],\"query\":\"\",\"ageGroup\":\"all\",\"category\":\"all\",\"sort\":\"newest\"}";
            HttpResponse<String> histResp = client.send(
                    HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/history/analyze"))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(histReq))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, histResp.statusCode(), "POST /api/history/analyze returns 200");
            Map<String, Object> histParsed = JsonCodec.parseObject(histResp.body());
            Map<?, ?> kpis = (Map<?, ?>) histParsed.get("kpis");
            assertEquals("+2.0 kg", kpis.get("weightDeltaText"), "HistoryService computes weight delta in Java");

            pass("Live HttpServer REST API & static HTML serving");
        } finally {
            server.stop(0);
        }
    }

    private static void pass(String name) {
        passed++;
        System.out.println("[PASS] " + name);
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(msg + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    private static void assertApprox(double expected, double actual, double tol, String msg) {
        if (Math.abs(expected - actual) > tol) {
            throw new AssertionError(msg + " (expected=" + expected + ", actual=" + actual + ", tol=" + tol + ")");
        }
    }

    private static void assertThrowsValidation(Runnable fn, String expectedField) {
        try {
            fn.run();
        } catch (ValidationException ex) {
            if (!ex.getFieldErrors().containsKey(expectedField)) {
                throw new AssertionError("Expected validation error on field '" + expectedField + "', got " + ex.getFieldErrors());
            }
            return;
        }
        throw new AssertionError("Expected ValidationException for field '" + expectedField + "'");
    }
}
