# Architectures, slices and modules

Read this when you write `layeredArchitecture()`, `onionArchitecture()`, cycle checks with `slices()`, a custom `SliceAssignment`, `modules()` rules, or tune cycle detection.

## Contents
- [Layered architecture](#layered-architecture)
- [Onion (hexagonal) architecture](#onion-hexagonal-architecture)
- [Slices](#slices)
- [Custom slices: SliceAssignment](#custom-slices-sliceassignment)
- [Cycle detection settings and CycleDetector](#cycle-detection-settings-and-cycledetector)
- [Modularization: modules()](#modularization-modules)
- [Beyond the ArchUnit guide](#beyond-the-archunit-guide)

## Layered architecture

Entry point: `com.tngtech.archunit.library.Architectures` (`layeredArchitecture()`, `onionArchitecture()`; for now only these two styles).

```java
layeredArchitecture()
    .consideringAllDependencies()
    .layer("Controller").definedBy("..controller..")
    .layer("Service").definedBy("..service..")
    .layer("Persistence").definedBy("..persistence..")

    .whereLayer("Controller").mayNotBeAccessedByAnyLayer()
    .whereLayer("Service").mayOnlyBeAccessedByLayers("Controller")
    .whereLayer("Persistence").mayOnlyBeAccessedByLayers("Service")
```

Violations shown in the guide: an access that **bypasses** layers (Controller → Persistence) and accesses **against** the layers (Service → Controller, Persistence → Service). `definedBy(..)` takes package identifiers (`references/package-identifiers.md`). The guide shows only this example (with `consideringAllDependencies()`); it documents no other layered options.

Source: https://www.archunit.org/userguide/html/000_Index.html#_what_to_check (ArchUnit 1.5.1)

## Onion (hexagonal) architecture

The guide equates "Onion Architecture" with "Hexagonal Architecture" / "Ports and Adapters" and follows Jeffrey Palermo's description.

```java
onionArchitecture()
        .domainModels("com.myapp.domain.model..")
        .domainServices("com.myapp.domain.service..")
        .applicationServices("com.myapp.application..")
        .adapter("cli", "com.myapp.adapter.cli..")
        .adapter("persistence", "com.myapp.adapter.persistence..")
        .adapter("rest", "com.myapp.adapter.rest..");
```

What it enforces:
- `domainModels`: domain entities; the domain model must be independent (no dependency on domain services).
- `domainServices`: services using the entities of `domainModels`.
- `applicationServices`: services and configuration to run the application and use cases; may use the domain; **the domain must not depend on application**.
- `adapter(name, packages...)`: connection to external systems/infrastructure; may use domain and application; **no adapter may depend on another adapter**; neither domain nor application may depend on any adapter.

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Slices

Entry point: `com.tngtech.archunit.library.dependencies.SlicesRuleDefinition`. Two rules: `beFreeOfCycles()` and `notDependOnEachOther()`. `matching(..)` takes a package identifier; the segments captured by `(*)` / `(**)` are the **slice identifier**.

```java
// one slice per first package after 'myapp', checked for cycles
SlicesRuleDefinition.slices().matching("..myapp.(*)..").should().beFreeOfCycles()

// all subpackages of 'myapp'
SlicesRuleDefinition.slices().matching("..myapp.(**)").should().beFreeOfCycles()

// slices = packages between 'myapp' and 'service', which must not depend on each other
SlicesRuleDefinition.slices().matching("..myapp.(**).service..").should().notDependOnEachOther()

// What to Check example
slices().matching("com.myapp.(*)..").should().beFreeOfCycles()
```

Remember: `(*)` = one segment, `(**)` = any number (also zero); `(..)` is invalid.

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Custom slices: SliceAssignment

When the package structure is inconsistent (legacy), map each `JavaClass` to a `SliceIdentifier`; classes with the same identifier form one slice; `SliceIdentifier.ignore()` leaves a class out of all slices.

```java
SliceAssignment legacyPackageStructure = new SliceAssignment() {
    // which classes belong together in the same slice
    @Override
    public SliceIdentifier getIdentifierOf(JavaClass javaClass) {
        if (javaClass.getPackageName().startsWith("com.oldapp")) {
            return SliceIdentifier.of("Legacy");
        }
        if (javaClass.getName().contains(".esb.")) {
            return SliceIdentifier.of("ESB");
        }
        // if the class does not match anything, we ignore it
        return SliceIdentifier.ignore();
    }

    // part of the rule description if the test fails
    @Override
    public String getDescription() {
        return "legacy package structure";
    }
};

SlicesRuleDefinition.slices().assignedFrom(legacyPackageStructure).should().beFreeOfCycles()
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Cycle detection settings and CycleDetector

`archunit.properties` (shared by `slices()` and `modules()`):

| Property | Default | Effect |
|---|---|---|
| `cycles.maxNumberToDetect` | `100` | maximum number of cycles to detect (limits CPU and heap) |
| `cycles.maxNumberOfDependenciesPerEdge` | `20` | maximum dependencies **reported** per cycle edge; all dependencies are still analyzed; heap grows with edges × cycles |

The algorithm without rule syntax: `com.tngtech.archunit.library.cycle_detection.CycleDetector`, generic over `NODE` and `EDGE implements Edge<NODE>` (custom edge types can carry meta-information):

```java
Cycles<Edge<MyNode>> foundCycles = CycleDetector.detectCycles(nodes, edges);
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Modularization: modules()

Entry point `ModuleRuleDefinition`, producing `ArchModule`s. ArchUnit does not compete with JPMS (compile-time checks); it brings JPMS-like rules to older code (e.g. Java 8) or adds rules on top of a module system.

```java
ModuleRuleDefinition.modules().definedByPackages("..example.(*)..").should().beFreeOfCycles();
```

`definedByPackages(..)` has the same semantics as `slices().matching(..)`; the cycle settings above apply too.

Modules by annotation on the root `package-info.java`:

```java
@AppModule(
  name = "Module One",
  allowedDependencies = {"Module Two", "Module Three"},
  exposedPackages = {"..module_one.api.."}
)
package com.myapp.example.module_one;
```

```java
modules()
  .definedByAnnotation(AppModule.class)
  .should().respectTheirAllowedDependenciesDeclaredIn("allowedDependencies",
      consideringOnlyDependenciesInAnyPackage("..example.."))
  .andShould().onlyDependOnEachOtherThroughPackagesDeclaredIn("exposedPackages")
```

Any module dependency not listed in `allowedDependencies` is a violation; any dependency whose target package matches none of `exposedPackages` is a violation. More options: https://github.com/TNG/ArchUnit-Examples/blob/main/example-junit6/src/test/java/com/tngtech/archunit/exampletest/junit6/ModulesTest.java

Core API without rules:

```java
ArchModules<?> modules = ArchModules.defineByPackages("..example.(*)..").modularize(javaClasses);
ArchModule<?> coreModule = modules.getByIdentifier("core");
Set<? extends ModuleDependency<?>> coreDependencies = coreModule.getModuleDependenciesFromSelf();
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Beyond the ArchUnit guide

The 1.5.1 user guide documents only the examples above. The following API exists in `Architectures` (from memory, **not** in the guide: check the Javadoc of `Architectures.LayeredArchitecture` / `OnionArchitecture` for 1.5.1 before relying on exact signatures):
- Dependency scope of `layeredArchitecture()`: `consideringAllDependencies()` (all, including `java.lang`…), `consideringOnlyDependenciesInLayers()`, `consideringOnlyDependenciesInAnyPackage(..)`.
- `optionalLayer("Name")` for a layer that may be empty; `withOptionalLayers(true)` to let all layers (or, in onion, all components) be empty.
- `whereLayer("A").mayOnlyAccessLayers("B")` / `mayNotAccessAnyLayer()` restrict outgoing access.
- `ignoreDependency(Origin.class, Target.class)` or `ignoreDependency(originPredicate, targetPredicate)` to exclude known dependencies; available on both layered and onion.
- `ensureAllClassesAreContainedInArchitecture()` to fail on classes that belong to no layer.
