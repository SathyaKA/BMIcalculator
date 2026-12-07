# College Viva Guide — Java Classes & OOP Architecture

This guide explains the object-oriented design, package structure, and key Java concepts implemented in **Smart BMI Calculator**.

## 1. Layered Package Architecture

| Package | Responsibility | Classes |
| :--- | :--- | :--- |
| `com.smartbmi` | Server entry point & configuration | `MainServer` |
| `com.smartbmi.api` | HTTP transport, routing, static serving, JSON serialization | `BmiHttpHandler`, `StaticFileHandler`, `JsonCodec` |
| `com.smartbmi.model` | Immutable/encapsulated domain DTOs, enums, exceptions | `BmiRequest`, `BmiResult`, `BmiCategory`, `AgeGroup`, `Sex`, `HeightUnit`, `WeightUnit`, `ValidationException` |
| `com.smartbmi.service` | Validation, SI conversion, Adult & WHO LMS calculations | `BmiCalculator`, `InputValidator`, `UnitConverter`, `WhoBmiForAgeService` |

## 2. Class-by-Class Explanation

- **`MainServer`**: Bootstraps `com.sun.net.httpserver.HttpServer`, wires dependencies (`WhoBmiForAgeService`, `InputValidator`, `BmiCalculator`) via constructor injection, configures an 8-thread executor pool, and registers a JVM shutdown hook for clean resource release.
- **`BmiCalculator`**: The central domain orchestrator. Depends on `InputValidator` and `WhoBmiForAgeService` via dependency injection, computes $\text{BMI} = \text{weight}_{\text{kg}} / \text{height}_{\text{m}}^2$, and branches cleanly between adult rules ($\ge 20$ years) and WHO BMI-for-age rules ($< 20$ years).
- **`UnitConverter`**: Stateless utility class (`private` constructor + `final` class + `public static final` conversion constants) normalizing `kg`, `g`, `lb` into kilograms and `cm`, `m`, `ft_in`, `ft`, `in` into metres.
- **`InputValidator`**: Enforces domain invariants (non-empty numeric inputs, age `0–120` years, months `0–11`, biological sex mandatory under age 20, realistic human bounds `1.0–500.0 kg` and `0.30–2.75 m`) and produces an immutable Java `record` (`ValidatedInput`).
- **`WhoBmiForAgeService`**: Loads official WHO daily (`bmianthro.txt`, 0–59 months) and monthly (`bfawho2007.txt`, 60–228 months) LMS reference tables into nested `Map<Integer, Map<Integer, LmsEntry>>` structures. Implements WHO's restricted/adjusted LMS z-score formula for $|z| > 3$ and maps z-scores to percentiles via an `erf(x)` approximation.
- **`BmiRequest` & `BmiResult`**: Encapsulated data transfer objects with `private final` fields. `BmiResult` uses the **Builder Pattern** (`BmiResult.builder()...build()`) so a 20+ field response object remains readable, type-safe, and immutable after construction.
- **`BmiCategory`, `AgeGroup`, `Sex`, `HeightUnit`, `WeightUnit`**: Type-safe Java `enum`s encapsulating display labels, semantic color keys, WHO numeric codes, and parsing helpers (`fromString`).
- **`ValidationException`**: Custom unchecked exception carrying a `Map<String, String>` of field-level errors so `BmiHttpHandler` can return structured `400 Bad Request` JSON payloads.
- **`BmiHttpHandler` & `StaticFileHandler`**: Implement `com.sun.net.httpserver.HttpHandler`, demonstrating **polymorphism** and interface-based request dispatching, CORS preflight handling, body-size limiting, and path-traversal protection (`normalize().startsWith(DISK_ROOT)`).
- **`JsonCodec`**: Custom recursive-descent JSON parser and serializer requiring zero third-party JARs.

## 3. Core OOP Concepts Demonstrated (Viva Talking Points)

1. **Encapsulation**: All model fields are `private final` with controlled getters; `BmiResult` can only be instantiated via `BmiResult.Builder`.
2. **Abstraction & Separation of Concerns**: HTTP transport (`BmiHttpHandler`), validation (`InputValidator`), unit conversion (`UnitConverter`), WHO statistical lookups (`WhoBmiForAgeService`), and BMI orchestration (`BmiCalculator`) are cleanly decoupled.
3. **Polymorphism**: Both `BmiHttpHandler` and `StaticFileHandler` implement `HttpHandler` (`handle(HttpExchange)`), allowing `HttpServer` to dispatch routes uniformly.
4. **Composition / Dependency Injection**: `BmiCalculator` composes `InputValidator` and `WhoBmiForAgeService` through its constructor rather than hardcoding `new` inside methods, improving testability.
5. **Immutability & Modern Java Features**: Uses Java `record`s (`ValidatedInput`, `LmsEntry`, `WhoAssessment`), switch expressions (`switch (unit) { ... }`), pattern matching `instanceof`, and `Objects.requireNonNull`.
6. **Exception Handling**: Domain errors raise `ValidationException` with field context, cleanly translated into HTTP `400` responses without exposing internal stack traces.
