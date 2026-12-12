# archunit.properties: location, overrides and all keys

Read this when you write or review `archunit.properties`, pass `-Darchunit.*` system properties, or need the key and default for a setting (resolution, iterations, empty should, cycles, freezing, JUnit filters, failure format, MD5).

## Contents
- [Where the file lives](#where-the-file-lives)
- [Overriding with system properties](#overriding-with-system-properties)
- [All keys in the 1.5.1 guide](#all-keys-in-the-151-guide)
- [Custom failure format](#custom-failure-format)

## Where the file lives

Put `archunit.properties` in the **root of the classpath** (e.g. `src/test/resources`). ArchUnit uses **exactly** the `archunit.properties` returned by the context `ClassLoader` from the classpath root, via standard Java resource loading; only that one file is used.

Source: https://www.archunit.org/userguide/html/000_Index.html#_advanced_configuration (ArchUnit 1.5.1)

## Overriding with system properties

Any property of `archunit.properties` can be overridden by a system property of the JVM running ArchUnit, **prefixed with `archunit.`**:

```
-Darchunit.propertyName=propertyValue
-Darchunit.resolveMissingDependenciesFromClassPath=false
-Darchunit.junit.testFilter=my_custom_rule_field
-Darchunit.freeze.store.default.allowStoreCreation=true
```

In the file the key has **no** prefix (`junit.testFilter=...`); on the command line it does (`-Darchunit.junit.testFilter=...`). The system property must reach the JVM that runs the tests (with Maven Surefire or Gradle that is the forked test JVM, not the build tool's JVM — not from the guide, standard build behaviour).

Source: https://www.archunit.org/userguide/html/000_Index.html#_advanced_configuration (ArchUnit 1.5.1)

## All keys in the 1.5.1 guide

| Key | Default | Effect | Details in |
|---|---|---|---|
| `resolveMissingDependenciesFromClassPath` | resolve from classpath | `false`: never resolve missing classes, stub them | `importing-and-missing-classes.md` |
| `classResolver` | — | FQN of a `ClassResolver`, e.g. `com.tngtech.archunit.core.importer.resolvers.SelectedClassResolverFromClasspath` | `importing-and-missing-classes.md` |
| `classResolver.args` | — | comma-separated args (resolver needs a public `List<String>` constructor) | `importing-and-missing-classes.md` |
| `import.dependencyResolutionProcess.maxIterationsForMemberTypes` | `1` | resolution depth; `-1` unlimited, `0` off | `importing-and-missing-classes.md` |
| `import.dependencyResolutionProcess.maxIterationsForAccessesToTypes` | `1` | idem | idem |
| `import.dependencyResolutionProcess.maxIterationsForSupertypes` | `-1` | idem | idem |
| `import.dependencyResolutionProcess.maxIterationsForPermittedSubclasses` | `-1` | idem | idem |
| `import.dependencyResolutionProcess.maxIterationsForEnclosingTypes` | `-1` | idem | idem |
| `import.dependencyResolutionProcess.maxIterationsForAnnotationTypes` | `-1` | idem | idem |
| `import.dependencyResolutionProcess.maxIterationsForGenericSignatureTypes` | `-1` | idem | idem |
| `enableMd5InClassSources` | `false` | record MD5 of imported classes (`javaClass.getSource().get().getMd5sum()`) | — |
| `archRule.failOnEmptyShould` | `true` (fail) | `false`: allow should-clauses with no input for all rules | `lang-api-and-rule-text.md` |
| `failureDisplayFormat` | built-in | FQN of a `com.tngtech.archunit.lang.FailureDisplayFormat` | below |
| `cycles.maxNumberToDetect` | `100` | max cycles detected | `architectures-slices-modules.md` |
| `cycles.maxNumberOfDependenciesPerEdge` | `20` | max dependencies reported per edge | idem |
| `freeze.store.default.path` | — | text store location | `freezing-rules.md` |
| `freeze.store.default.allowStoreCreation` | `false` | allow creating a new store | idem |
| `freeze.store.default.allowStoreUpdate` | `true` | allow updating stored violations | idem |
| `freeze.refreeze` | `false` | accept all current violations, report success | idem |
| `freeze.store` / `freeze.store.<prop>` | text store | custom `ViolationStore` and its init properties | idem |
| `freeze.lineMatcher` | ignores line numbers | custom `ViolationLineMatcher` | idem |
| `junit.testFilter` | — | run only these `@ArchTest` field/method names, comma-separated | `installation-and-junit.md` |
| `junit.displayName.replaceUnderscoresBySpaces` | `false` | `_` → space in display names | idem |

Related file (not a property): `archunit_ignore_patterns.txt` in the classpath root, one regex per line, `#` comments (`lang-api-and-rule-text.md`).

Sources: https://www.archunit.org/userguide/html/000_Index.html#_advanced_configuration, https://www.archunit.org/userguide/html/000_Index.html#_the_library_api, https://www.archunit.org/userguide/html/000_Index.html#_junit_support (ArchUnit 1.5.1)

## Custom failure format

Implement `com.tngtech.archunit.lang.FailureDisplayFormat` and set `failureDisplayFormat=some.pkg.MyCustomFailureDisplayFormat`. Example shortening fully qualified class names:

```java
private static class SimpleClassNameFailureFormat implements FailureDisplayFormat {
    @Override
    public String formatFailure(HasDescription rule, FailureMessages failureMessages, Priority priority) {
        String failureDetails = failureMessages.stream()
                .map(message -> message.replaceAll("<(?:\\w+\\.)+([A-Z][^>]*)>", "<$1>"))
                .collect(joining(lineSeparator()));

        return String.format("Architecture Violation [Priority: %s] - Rule '%s' was violated (%s):%n%s",
                priority.asString(), rule.getDescription(), failureMessages.getInformationAboutNumberOfViolations(), failureDetails);
    }
}
```

Violation texts are free-form (custom predicates/conditions), so plain text parsing is the only way for now.

Source: https://www.archunit.org/userguide/html/000_Index.html#_advanced_configuration (ArchUnit 1.5.1)
