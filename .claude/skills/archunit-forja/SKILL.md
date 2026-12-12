---
name: archunit-forja
description: "ArchUnit 1.5.x (current 1.5.1) small print for architecture tests in Java/Kotlin - which artifact for JUnit 6, 5 or 4, @AnalyzeClasses import and cache, @ArchIgnore, junit.testFilter, package identifiers (.., *, (*), (**)), layered/onion architectures, slices, modules, FreezingArchRule and its store, failOnEmptyShould, missing classes, archunit.properties and -Darchunit.* overrides, PlantUML, metrics. Use it whenever test code, a pom/Gradle build or an archunit.properties uses ArchUnit."
license: "MIT (skill text, see LICENSE); ArchUnit user guide excerpts are Apache-2.0, © TNG Technology Consulting GmbH — see NOTICE.md"
paths: ["**/*Test.java", "**/*Tests.java", "**/pom.xml", "**/build.gradle*", "**/archunit.properties", "**/archunit_ignore_patterns.txt"]
metadata:
  framework-version: "1.5.1"
  forja-revision: "1"
  forja-version: "1.5.1-1"
---

# ArchUnit 1.5

ArchUnit imports compiled classes and checks architecture rules from any Java test. You know the fluent API well; answers go wrong in the **small print**: which artifact fits which JUnit, what `@AnalyzeClasses` imports by default, what `..` or `(*)` really match, which properties exist and their defaults, how frozen violations are stored. Every fact in `references/` was checked against the official **ArchUnit 1.5.1 user guide**, and each section ends with its official URL.

## How to work
1. Before stating an artifact, annotation attribute, pattern meaning, property key or default, **read the reference for that topic** (table below). Read only the one you need; each is self-contained.
2. If the reference does not cover a detail, say so and point to the URL at the end of its sections rather than guessing. Sections titled "Beyond the ArchUnit guide" are from memory: say so when you use them.
3. Keep ArchUnit facts apart from your own design advice (DDD, hexagonal, Spring layering): the guide only defines what ArchUnit checks. Label your advice as yours.
4. When a rule must pass or fail on purpose, reason with the package identifier table and the import scope, not intuition.

## Need… → read
| You need to… | Read |
|---|---|
| Add ArchUnit to Maven/Gradle, pick the JUnit 4/5/6 artifact, write `@AnalyzeClasses`/`@ArchTest`, cache, `@ArchIgnore`, `ArchTests.in`, `junit.testFilter`, display names | `references/installation-and-junit.md` |
| `ClassFileImporter`, `ImportOption`, missing classes and stubs, `classResolver`, resolution iterations, `reflect()` | `references/importing-and-missing-classes.md` |
| Write or read a package pattern (`..`, `*`, `(*)`, `(**)`, `[a\|b]`) | `references/package-identifiers.md` |
| Class/member rules, custom `DescribedPredicate`/`ArchCondition`, `because` vs `as`, priority, empty should, `archunit_ignore_patterns.txt` | `references/lang-api-and-rule-text.md` |
| `layeredArchitecture()`, `onionArchitecture()`, `slices()`, `SliceAssignment`, cycles, `modules()` | `references/architectures-slices-modules.md` |
| `GeneralCodingRules`, `DependencyRules`, `ProxyRules`, PlantUML diagrams as rules | `references/general-rules-and-plantuml.md` |
| `FreezingArchRule`, `ViolationStore`, store path, creation/update in CI, refreeze, line matcher | `references/freezing-rules.md` |
| Any `archunit.properties` key, its default, `-Darchunit.*` overrides, custom failure format | `references/archunit-properties.md` |
| Lakos, Martin or Dowalil metrics | `references/metrics.md` |

## Facts that are often wrong (verified for 1.5.1)
- **Artifacts** (group `com.tngtech.archunit`, version `1.5.1`, test scope): `archunit-junit6` for JUnit 6, `archunit-junit5` for JUnit 5, `archunit-junit4` for JUnit 4, `archunit` for any other framework. `archunit-junit5/6` are convenience artifacts bringing `-api` and `-engine`; `-engine-api` is for tools (`FieldSelector`). JUnit 4 needs `@RunWith(ArchUnitRunner.class)`; 5 and 6 do not.
- **`@Disabled` has no effect** on `@ArchTest` rules in JUnit 5/6: use `@ArchIgnore`. Display names: not `@DisplayNameGeneration` but `junit.displayName.replaceUnderscoresBySpaces=true`.
- **`junit.testFilter`** takes `@ArchTest` **field or method names**, comma-separated; as a system property `-Darchunit.junit.testFilter=...`. Every key can be overridden as `-Darchunit.<key>`; the file is the single `archunit.properties` at the classpath root.
- **`@AnalyzeClasses` without `packages`/`packagesOf`/`classes`/`locations`** imports **the test class's package**, not the classpath; `wholeClasspath = true` for everything. The location cache reuses classes only for the exact same set of locations (soft references); `CacheMode.PER_CLASS` disables it.
- **Package identifiers match the package name, not the class name**: `..SomeService` never matches class `SomeService`. `*` = exactly one segment; `..` = any number **including zero** (`com.myapp..` matches `com.myapp`); `(*)`/`(**)` capture; `(..)` is invalid.
- **Empty should fails by default** (`archRule.failOnEmptyShould=true`); per rule `allowEmptyShould(true)`.
- **`because(..)` appends** a reason; **`as(..)` replaces** the whole description.
- **`freeze.store.default.allowStoreCreation` defaults to `false`**, `allowStoreUpdate` to `true`, `freeze.refreeze` to `false`; line numbers are ignored by default.
- **Missing classes** are resolved from the classpath by default; `resolveMissingDependenciesFromClassPath=false` stubs them, and stubs lack superclasses and annotations.

## Rules
1. **Prefer the JUnit support** (`@AnalyzeClasses` + `@ArchTest` static fields/methods) over importing in every test; exclude tests and JARs with `importOptions` when you check production code.
2. **Never weaken `failOnEmptyShould` globally** to make a rule pass: fix the `that(..)` or use `allowEmptyShould(true)` on that rule only.
3. **Legacy code**: freeze rules (`FreezingArchRule.freeze`) or use `archunit_ignore_patterns.txt`, rather than not covering code; commit the store and keep store creation off in CI.
4. **Explain non-obvious rules** with `because(..)`.
5. **Do not invent API**: the guide documents few options of `layeredArchitecture()`/`onionArchitecture()`; for anything beyond its examples, say it is from memory and point to the Javadoc.
