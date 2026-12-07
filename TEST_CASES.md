# Test Cases & Expected Outputs

All backend and full-stack test cases below are verified automatically by [BmiTestRunner.java](file:///d:/BMIcals/src/test/java/com/smartbmi/BmiTestRunner.java) (9 Java test suites) and the headless Chrome end-to-end integration test.

## 1. Unit Conversion & Adult BMI Boundary Cases

| ID | Input | Normalized SI | Expected BMI | Expected Category / Output |
| :--- | :--- | :--- | :--- | :--- |
| TC-01 | Age `25y 0m`, `1.75 m`, `56.6 kg` | `56.60 kg`, `1.7500 m` | `18.5` (`18.4816`) | `UNDERWEIGHT` (`< 18.5` unrounded) |
| TC-02 | Age `25y 0m`, `1.75 m`, `56.66 kg` | `56.66 kg`, `1.7500 m` | `18.5` (`18.5012`) | `NORMAL`; Healthy weight `56.7–76.3 kg` |
| TC-03 | Age `30y 0m`, `175 cm`, `76.5 kg` | `76.50 kg`, `1.7500 m` | `25.0` (`24.9796`) | `NORMAL` (`< 25.0` unrounded) |
| TC-04 | Age `30y 0m`, `175 cm`, `76.6 kg` | `76.60 kg`, `1.7500 m` | `25.0` (`25.0122`) | `OVERWEIGHT` (`>= 25.0`) |
| TC-05 | Age `40y 0m`, `175 cm`, `91.9 kg` | `91.90 kg`, `1.7500 m` | `30.0` (`30.0082`) | `OBESITY` (`>= 30.0`) |
| TC-06 | Age `28y 0m`, `5 ft 9 in`, `154.32 lb` | `70.00 kg`, `1.7526 m` | `22.8` | `NORMAL` |
| TC-07 | `70000 g` weight, `175 cm` height | `70.00 kg`, `1.7500 m` | `22.9` | `NORMAL` |

## 2. Input Validation & Edge Cases

| ID | Invalid Input | Expected HTTP / Exception | Expected Field Error |
| :--- | :--- | :--- | :--- |
| TC-08 | `ageYears: null` | `400` / `ValidationException` | `ageYears`: `"Please enter age in years (0 to 120)."` |
| TC-09 | `ageYears: -1` | `400` / `ValidationException` | `ageYears`: `"Age in years must be between 0 and 120."` |
| TC-10 | `heightPrimary: -170` cm | `400` / `ValidationException` | `heightPrimary`: `"Height must be greater than zero."` |
| TC-11 | `weightValue: 0` kg | `400` / `ValidationException` | `weightValue`: `"Weight must be greater than zero."` |
| TC-12 | `heightPrimary: 350` cm | `400` / `ValidationException` | `heightPrimary`: unrealistic range (`0.30 m – 2.75 m`) |
| TC-13 | `weightValue: 600` kg | `400` / `ValidationException` | `weightValue`: unrealistic range (`1.0 kg – 500.0 kg`) |
| TC-14 | `5 ft 12 in` (`FEET_INCHES`) | `400` / `ValidationException` | `heightInches`: `"Inches must be between 0 and 11.99."` |
| TC-15 | `ageYears: 12`, `sex: unspecified` | `400` / `ValidationException` | `sex`: Biological sex required under age 20 |

## 3. WHO BMI-for-Age Under-20 Cases

| ID | Input | WHO Dataset | Expected Z-Score & Percentile | Expected Category |
| :--- | :--- | :--- | :--- | :--- |
| TC-16 | `10y 0m` (`120 mo`), `Male`, `140 cm`, `32.23 kg` | WHO 2007 (`bfawho2007.txt`) | `z ≈ 0.00 SD`, `~50.0th pct` | `WHO_NORMAL` |
| TC-17 | `10y 0m` (`120 mo`), `Male`, `140 cm`, `46.0 kg` | WHO 2007 (`bfawho2007.txt`) | `z > +2.0 SD` | `WHO_OBESITY` |
| TC-18 | `2y 0m` (`24 mo`), `Female`, `86 cm`, `11.6 kg` | WHO 0–5y (`bmianthro.txt`) | `-2.0 <= z <= +1.0` | `WHO_NORMAL` |
| TC-19 | `2y 0m` (`24 mo`), `Female`, `86 cm`, `13.0 kg` | WHO 0–5y (`bmianthro.txt`) | `+1.0 < z <= +2.0` | `WHO_RISK_OF_OVERWEIGHT` |
| TC-20 | `2y 0m` (`24 mo`), `Female`, `86 cm`, `18.0 kg` | WHO 0–5y (`bmianthro.txt`) | Adjusted `z > +3.0` | `WHO_OBESITY` |
| TC-21 | `19y 6m` (`234 mo`), `Female`, `165 cm`, `60 kg` | Boundary (> 228 mo) | `whoDataAvailable: false`, `z: null` | `WHO_INTERPRETATION_UNAVAILABLE` (transparent notice, no fabricated score) |

## 4. Frontend, LocalStorage, Chart.js, PDF & Theme Verification

| ID | Scenario | Expected Behavior |
| :--- | :--- | :--- |
| TC-22 | Theme Switcher (`Fitness Premium` ↔ `Dark Mode`) | Updates `data-theme`, persists in `localStorage`, reloads consistently across all 4 pages |
| TC-23 | Save to History & Duplicate Prevention | Saves only when user clicks `Save to History`; clicking again on identical day/measurements avoids duplicate entry |
| TC-24 | History Chart.js & Filters | Renders BMI + Weight dual-axis line chart; Age Group / Category / Search filters update both table and chart |
| TC-25 | Edit & Delete `<dialog>` Modals | Edit recalculates via `POST /api/bmi/calculate`; Delete and Clear All prompt native confirmation dialogs |
| TC-26 | PDF Report Generation | Downloads `SmartBMI-Report-YYYY-MM-DD.pdf` containing date, inputs, BMI, category, gauge image, and disclaimer |
| TC-27 | Mobile Responsive Layout (`390×844`) | Zero horizontal overflow (`scrollWidth <= innerWidth`) across `index.html`, `calculator.html`, `history.html`, `about.html` |
