# Installation and JUnit support

Read this when you add ArchUnit to a Maven or Gradle build, pick the artifact for JUnit 4, 5 or 6, write an `@AnalyzeClasses` test class, control what it imports and caches, skip or group rules, run a single rule, or change display names.

## Contents
- [Modules](#modules)
- [Dependencies](#dependencies)
- [Writing JUnit tests](#writing-junit-tests)
- [What @AnalyzeClasses imports](#what-analyzeclasses-imports)
- [The cache](#the-cache)
- [Ignoring, grouping, filtering, display names](#ignoring-grouping-filtering-display-names)
- [Beyond the ArchUnit guide](#beyond-the-archunit-guide)

## Modules

The production modules of ArchUnit 1.5.1:

| Module | Contains |
|---|---|
| `archunit` | The core: `ClassFileImporter`, the domain objects, the rule syntax infrastructure. |
| `archunit-junit4` | JUnit 4 integration, in particular the `ArchUnitRunner` that caches imported classes. |
| `archunit-junit5-api`, `archunit-junit5-engine`, `archunit-junit5-engine-api` | JUnit 5 integration. |
| `archunit-junit6-api`, `archunit-junit6-engine`, `archunit-junit6-engine-api` | JUnit 6 integration. |

For JUnit 5 and 6 (`archunit-junit*-*`):
- `archunit-junit*-api`: the user API to write tests (`@AnalyzeClasses`, `@ArchTest`, …).
- `archunit-junit*-engine`: the runtime engine (the `TestEngine`) that runs them.
- `archunit-junit*-engine-api`: API for **tools** that want finer control over running ArchUnit JUnit tests, in particular a `FieldSelector` to make the `ArchUnitTestEngine` run a specific rule field. Ordinary test code does not need it.

`archunit-example` holds example rules and code that violates them; for the last released version see https://github.com/TNG/ArchUnit-Examples.

Source: https://www.archunit.org/userguide/html/000_Index.html#_introduction (ArchUnit 1.5.1)

## Dependencies

All artifacts are in Maven Central, group `com.tngtech.archunit`, version `1.5.1`, test scope.

| Test framework | Artifact to declare |
|---|---|
| JUnit 6 | `archunit-junit6` |
| JUnit 5 | `archunit-junit5` |
| JUnit 4 | `archunit-junit4` |
| Any other framework that runs Java code (TestNG, Spock, plain `main`…) | `archunit` (core only, no JUnit integration) |

`archunit-junit5` and `archunit-junit6` follow the JUnit Jupiter pattern: one artifact holds the API (compile-time dependencies to write tests), another the `TestEngine` used at runtime, and the **convenience artifact** pulls in both, transitively, "with the correct scope". So declare only the convenience artifact as a test dependency; you do not list `-api` and `-engine` yourself.

```xml
<!-- pom.xml -->
<dependency>
    <groupId>com.tngtech.archunit</groupId>
    <artifactId>archunit-junit6</artifactId> <!-- archunit-junit5 for JUnit 5 -->
    <version>1.5.1</version>
    <scope>test</scope>
</dependency>
```

```groovy
// build.gradle
dependencies {
    testImplementation 'com.tngtech.archunit:archunit-junit6:1.5.1'   // or archunit-junit5 / archunit-junit4 / archunit
}
```

Pitfalls:
- Match the artifact to the JUnit generation the project actually uses: `archunit-junit6` for JUnit 6, `archunit-junit5` for JUnit 5, `archunit-junit4` for JUnit 4.
- A Maven plugin to run ArchUnit rules straight from Maven exists, made by Société Générale (not by TNG): https://github.com/societe-generale/arch-unit-maven-plugin.

Source: https://www.archunit.org/userguide/html/000_Index.html#_installation (ArchUnit 1.5.1)

## Writing JUnit tests

The JUnit support caches imported classes between tests and removes boilerplate (no `new ClassFileImporter()` per test, no forgotten `check(..)`). Tests look the same in JUnit 4, 5 and 6; the only difference is that **JUnit 4 needs `@RunWith(ArchUnitRunner.class)`**, while JUnit 5 and 6 pick up ArchUnit's `TestEngine` transparently.

```java
// @RunWith(ArchUnitRunner.class) // only for JUnit 4
@AnalyzeClasses(packages = "com.myapp")
public class ArchitectureTest {

    // ArchRules can be declared as static fields and will be evaluated
    @ArchTest
    public static final ArchRule rule1 = classes().should()...;

    // static methods with a single JavaClasses argument reuse the cached classes
    @ArchTest
    public static void rule3(JavaClasses classes) {
        // ...
    }
}
```

The rules are `@ArchTest` members (not `@Test` methods); the support imports (or reuses) the classes and evaluates each `@ArchTest` rule against them.

Kotlin works the same way:

```kotlin
// @RunWith(ArchUnitRunner::class) // only for JUnit 4
@AnalyzeClasses(packagesOf = [MyArchitectureTest::class])
class MyArchitectureTest {
    @ArchTest
    val rule_as_field = ArchRuleDefinition.noClasses().should()...

    @ArchTest
    fun rule_as_method(importedClasses: JavaClasses) {
        val rule = ArchRuleDefinition.noClasses().should()...
        rule.check(importedClasses)
    }
}
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_junit_support (ArchUnit 1.5.1)

## What @AnalyzeClasses imports

| Attribute | Imports |
|---|---|
| none of `packages`, `packagesOf`, `classes`, `locations`, `wholeClasspath` (plain `@AnalyzeClasses`) | **the package of the annotated test class** (not the whole classpath) |
| `packages = {"com.myapp.subone", "com.myapp.subtwo"}` | those packages |
| `packagesOf = {SubOneConfiguration.class, SubTwoConfiguration.class}` | the packages those classes reside in (survives refactorings) |
| `classes = {String.class, Integer.class}` | exactly those classes; can be combined with `packages`, `packagesOf`, etc. — then **all** specified classes and packages are imported |
| `locations = MyLocationProvider.class` | the `Location`s (URLs) returned by your `LocationProvider.get(Class<?> testClass)` (which may inspect the test class, e.g. a custom annotation) |
| `wholeClasspath = true` | the whole classpath |
| `importOptions = {DoNotIncludeTests.class, DoNotIncludeJars.class}` | filter applied to the locations above (here: only production code, not from JARs) |

```java
public class MyLocationProvider implements LocationProvider {
    @Override
    public Set<Location> get(Class<?> testClass) {
        // determine Locations (= URLs) to import
    }
}

@AnalyzeClasses(locations = MyLocationProvider.class)
```

**Custom `ImportOption`**: implement `ImportOption` (`boolean includes(Location location)`, see `references/importing-and-missing-classes.md`) and pass the type in `importOptions`.

**Meta-annotation** to avoid repeating the configuration:

```java
@Retention(RetentionPolicy.RUNTIME)
@AnalyzeClasses(packagesOf = MyApplicationRoot.class, importOptions = DoNotIncludeTests.class)
public @interface AnalyzeMainClasses {}

@AnalyzeMainClasses
public class ArchitectureTest { /* ... */ }
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_junit_support (ArchUnit 1.5.1)

## The cache

The `JavaClass` cache works two ways:
1. **By test class**: the classes are reused by all rules in the same test class.
2. **By location** (the default `CacheMode`): another test class that imports **the exact same combination of locations** reuses the already imported classes. This cache uses **soft references**, so classes are dropped if the heap runs low; a big GC sweep can then cause a noticeable delay.

If no other test class will reuse the classes, turn off the location cache:

```java
@AnalyzeClasses(packages = "com.myapp.special", cacheMode = CacheMode.PER_CLASS)
```

With `CacheMode.PER_CLASS` the classes are only reused within that test class and dropped after all its tests have run.

Source: https://www.archunit.org/userguide/html/000_Index.html#_junit_support (ArchUnit 1.5.1)

## Ignoring, grouping, filtering, display names

### Ignore a rule: `@ArchIgnore`

```java
@ArchIgnore
@ArchTest
public static final ArchRule rule2 = classes().should()...;   // won't run
```

**JUnit 5 & 6: `@Disabled` has no effect on `@ArchTest` rules.** Use `@ArchIgnore`.

### Group rules: `ArchTests.in(..)`

Put rules in plain classes (no `@AnalyzeClasses` needed there) and include them from one test class; they are evaluated against the classes of **that** test's `@AnalyzeClasses`. Useful to reuse a rule library across projects or modules.

```java
public class ServiceRules {
    @ArchTest
    public static final ArchRule ruleOne = ...;
}

// @RunWith(ArchUnitRunner.class) // only for JUnit 4
@AnalyzeClasses
public class ArchitectureTest {
    @ArchTest
    static final ArchTests serviceRules = ArchTests.in(ServiceRules.class);

    @ArchTest
    static final ArchTests persistenceRules = ArchTests.in(PersistenceRules.class);
}
```

### Run only some rules: `junit.testFilter`

Set in `archunit.properties` the **field or method name(s)** of the `@ArchTest` members to run; join several names with `,`:

```properties
# archunit.properties
junit.testFilter=my_custom_rule_field
# several: junit.testFilter=rule_one,rule_two
```

Like every `archunit.properties` key, it can be passed as a JVM system property with the `archunit.` prefix:

```
-Darchunit.junit.testFilter=my_custom_rule_field
```

The value is a name of the rule's field or method (not a display name, not a class name).

### Readable display names: `junit.displayName.replaceUnderscoresBySpaces`

```properties
junit.displayName.replaceUnderscoresBySpaces=true
```

`some_Field_or_Method_rule` then appears as `some Field or Method rule` in the test report. Omitted or `false`: original rule names. This replaces JUnit 5's `@DisplayNameGeneration`, which the guide says "does not fit well with ArchUnit's rule execution"; the property also works for JUnit 4.

Source: https://www.archunit.org/userguide/html/000_Index.html#_junit_support (ArchUnit 1.5.1)

## Beyond the ArchUnit guide
- (Not from the ArchUnit guide) The names `ImportOption.DoNotIncludeTests` / `ImportOption.DoNotIncludeJars` are the nested classes of `ImportOption` used in `importOptions`; the guide only shows the simple names.
