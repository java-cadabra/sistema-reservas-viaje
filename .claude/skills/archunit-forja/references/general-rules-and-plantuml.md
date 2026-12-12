# General coding rules and PlantUML diagrams as rules

Read this when you use `GeneralCodingRules`, `DependencyRules`, `ProxyRules`, or check code against a PlantUML component diagram with `adhereToPlantUmlDiagram(..)`.

## Contents
- [General coding rules](#general-coding-rules)
- [PlantUML component diagrams as rules](#plantuml-component-diagrams-as-rules)
- [Diagram syntax rules](#diagram-syntax-rules)
- [Beyond the ArchUnit guide](#beyond-the-archunit-guide)

## General coding rules

In package `com.tngtech.archunit.library`:

| Class | Rules and conditions for… |
|---|---|
| `GeneralCodingRules` | no access to `System.out`/`System.err` (use logging); no generic exceptions thrown; no `java.util.logging` (use Log4j, Logback, SLF4J…); no JodaTime (use `java.time`); no field injection (use constructor injection) |
| `DependencyRules` | dependencies between classes, e.g. classes must not depend on classes from **upper** packages |
| `ProxyRules` | proxy usage, e.g. methods matching a predicate must not be called directly from within the same class |

The guide lists what they check, not the constant names; look them up in the class before writing them.

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## PlantUML component diagrams as rules

Package `com.tngtech.archunit.library.plantuml`. Components are mapped to classes via **stereotypes that are package identifiers**:

```java
URL myDiagram = getClass().getResource("my-diagram.puml");
classes().should(adhereToPlantUmlDiagram(myDiagram, consideringAllDependencies()));
```

```
@startuml
[Some Source] <<..some.source..>>
[Some Target] <<..some.target..>> as target

[Some Source] --> target
@enduml
```

Here a class `some.target.Target` accessing `some.source.Source` is a violation (only Source → Target is allowed).

Which dependencies are considered (`Configuration`):

| Configuration | Considers |
|---|---|
| `consideringAllDependencies()` | all dependencies, including `java.lang`, `java.util`… |
| `consideringOnlyDependenciesInDiagram()` | only dependencies specified in the diagram; any unknown dependency is ignored |
| `consideringOnlyDependenciesInAnyPackage("..some.package..")` | only dependencies to the given packages |

Further ignoring: `classes().should(adhereToPlantUmlDiagram(mydiagram).ignoreDependencies(predicate))` ("there are further ignore flavors available").

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Diagram syntax rules

1. Only **component diagrams**; components in bracket notation `[Some Component]`.
2. Each component has **at least one** stereotype (several allowed); every stereotype in the diagram must be **unique** and a **valid package identifier** (e.g. `<<..example..>>`).
3. Optional alias: `[Some Component] <<..example..>> as myalias` — alphanumeric, **not quoted**.
4. Optional color: `[Some Component] <<..example..>> #OrangeRed`.
5. Dependencies use arrows made **only of dashes** (`-->`), left to right `-->` or right to left `<--`, any number of dashes (`->`, `----->`).
6. Direction hints (`-up->`) and color directives (`-[#green]->`) are allowed.

Example diagram from ArchUnit-Examples: https://github.com/TNG/ArchUnit-Examples/blob/main/example-plain/src/test/resources/com/tngtech/archunit/exampletest/shopping_example.puml

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Beyond the ArchUnit guide
- (From memory, not in the guide; verify in the Javadoc) the static imports are `com.tngtech.archunit.library.plantuml.rules.PlantUmlArchCondition.adhereToPlantUmlDiagram` and `PlantUmlArchCondition.Configuration.consideringAllDependencies` (and siblings); overloads also accept a file path or `Path` besides a `URL`.
