# Smart BMI Calculator

A full-stack, responsive **Smart BMI Calculator** web application built with **Core Java 17+** (`com.sun.net.httpserver.HttpServer`), **HTML5/CSS3/vanilla JavaScript**, **Chart.js**, **jsPDF**, and official **World Health Organization (WHO) BMI-for-Age LMS reference tables** for children and adolescents under age 20.

## Features

- **Pure Java Backend (`HttpServer` + OOP Domain Layer)**
  - Exposes `POST /api/bmi/calculate`, `POST /api/bmi/convert`, `POST /api/history/analyze`, and `GET /api/health` with structured JSON responses, CORS headers, and field-level validation errors.
  - All unit conversion, input validation, adult classification, WHO child LMS z-score calculations, gauge angle math, history filtering/KPIs, and client-bridge script delivery (`FrontendScriptHandler`) reside strictly in Java.
- **Age-Aware Clinical Logic**
  - **Adults (20+ years):** Standard formula $\text{BMI} = \text{weight (kg)} / \text{height (m)}^2$, exact boundaries (`< 18.5`, `18.5–24.9`, `25.0–29.9`, `≥ 30.0`), and dynamic healthy weight range (`18.5–24.9 × h²`).
  - **Under 20 Years (0–19 years / 0–228 months):** Uses official WHO Child Growth Standards (`bmianthro.txt`, 0–59 months) and WHO Reference 2007 (`bfawho2007.txt`, 60–228 months) with WHO's restricted/adjusted LMS z-score formula (`|z| > 3`), standard normal percentile conversion, and age/sex-specific cutoffs.
  - **19y 1m – 19y 11m Transparency:** Explicitly notes that WHO 2007 reference tables stop at 228 months (19y 0m) while adult cutoffs start at 20 years—never fabricating percentiles or applying adult cutoffs prematurely.
- **Multi-Unit Input & Live Conversion**
  - Supports Metric and Imperial presets plus individual units: `kg`, `g`, `lb` and `cm`, `m`, `ft/in`, `ft`, `in`.
- **Two Selectable Themes**
  - **Fitness Premium** (default obsidian dark theme with electric lime & violet accents) and **Light Mode**, persisted in `localStorage` across all four pages (`Home`, `Calculator`, `History`, `About`).
- **Animated Semicircular SVG Gauge & Interactive History**
  - Smoothly animated SVG gauge adapting dynamically between adult BMI bands and WHO SD z-score bands.
  - LocalStorage persistence (explicit Save only, duplicate-save prevention), Chart.js BMI & weight trend chart, filters, edit/delete/clear confirmation `<dialog>` modals, and downloadable PDF reports via `jsPDF` (plus `@media print`).

## Prerequisites

- **Java Development Kit (JDK) 17 or newer** (verified on OpenJDK 25).
- Optional: **Apache Maven 3.8+** (`pom.xml` included).
- Any modern web browser (Chrome, Edge, Firefox, Safari).

## Project Architecture

```text
BMIcals/
├── pom.xml
├── run.ps1
├── test.ps1
├── README.md
├── VIVA_GUIDE.md
├── TEST_CASES.md
└── src/
    ├── main/
    │   ├── java/com/smartbmi/
    │   │   ├── MainServer.java              # HttpServer bootstrap & routing
    │   │   ├── api/
    │   │   │   ├── BmiHttpHandler.java      # REST API endpoints
    │   │   │   ├── FrontendScriptHandler.java # Serves browser DOM glue from Java
    │   │   │   ├── StaticFileHandler.java   # Serves HTML/CSS/vendor assets
    │   │   │   └── JsonCodec.java           # Zero-dependency JSON parser/serializer
    │   │   ├── model/
    │   │   │   ├── AgeGroup.java
    │   │   │   ├── BmiCategory.java
    │   │   │   ├── BmiRequest.java
    │   │   │   ├── BmiResult.java
    │   │   │   ├── HeightUnit.java
    │   │   │   ├── Sex.java
    │   │   │   ├── ValidationException.java
    │   │   │   └── WeightUnit.java
    │   │   └── service/
    │   │       ├── BmiCalculator.java       # Core BMI & routing orchestration
    │   │       ├── HistoryService.java      # History filtering, sorting & KPIs
    │   │       ├── InputValidator.java      # Domain & plausibility validation
    │   │       ├── UnitConverter.java       # SI conversion (kg, m)
    │   │       └── WhoBmiForAgeService.java # WHO 0–5y & 5–19y LMS engine
    │   └── resources/
    │       ├── who/
    │       │   ├── bmianthro.txt            # Official WHO 0–5y LMS dataset
    │       │   └── bfawho2007.txt           # Official WHO 5–19y LMS dataset
    │       └── public/
    │           ├── index.html
    │           ├── calculator.html
    │           ├── history.html
    │           ├── about.html
    │           ├── css/styles.css
    │           └── vendor/
    │               ├── chart.umd.min.js
    │               └── jspdf.umd.min.js
    └── test/java/com/smartbmi/
        └── BmiTestRunner.java               # Unit + live HttpServer integration tests
```

## How to Compile, Test, and Run Locally

### Option 1: PowerShell Scripts (Recommended on Windows)

```powershell
# Run the Java unit & API test suite
.\test.ps1

# Compile and start the server on http://localhost:8080/
.\run.ps1
```

### Option 2: Manual `javac` & `java`

```powershell
mkdir out -Force
$files = Get-ChildItem -Path src\main\java -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac --release 17 -encoding UTF-8 -d out $files
Copy-Item -Path src\main\resources\* -Destination out -Recurse -Force
java -cp out com.smartbmi.MainServer 8080
```

Then open **http://localhost:8080/** in your browser.

### Option 3: Maven (if installed)

```bash
mvn compile exec:java
```

## Educational Disclaimer

BMI is a population-level screening measure, not a medical diagnosis. It does not directly measure body fat percentage, muscle mass, or fat distribution. Consult a qualified healthcare professional for clinical interpretation.
