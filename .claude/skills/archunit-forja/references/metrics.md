# Software architecture metrics

Read this when you compute architecture metrics with ArchUnit: Lakos (CCD, ACD, RACD, NCCD), Robert C. Martin (Ce, Ca, I, A, D) or Dowalil visibility (RV, ARV, GRV).

## Contents
- [Components](#components)
- [Lakos: cumulative dependency metrics](#lakos-cumulative-dependency-metrics)
- [Robert C. Martin: component dependency metrics](#robert-c-martin-component-dependency-metrics)
- [Dowalil: visibility metrics](#dowalil-visibility-metrics)

## Components

Metrics are computed over a componentization: `com.tngtech.archunit.library.metrics.MetricsComponent`. Simplest case: packages as components, their classes as elements; component dependencies derive from class dependencies.

```java
import com.tngtech.archunit.library.metrics.ArchitectureMetrics;

JavaClasses classes = // ...
Set<JavaPackage> packages = classes.getPackage("com.example").getSubpackages();
// can also be created package-agnostic, compare MetricsComponents.from(..)
MetricsComponents<JavaClass> components = MetricsComponents.fromPackages(packages);
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Lakos: cumulative dependency metrics

`DependsOn` of a component = number of components reachable transitively from it, **including itself**.
- **CCD**: sum of all `DependsOn`.
- **ACD**: CCD / number of components.
- **RACD**: ACD / number of components.
- **NCCD**: CCD / CCD of a balanced binary tree with the same number of components.

In a cycle all elements share the same `DependsOn` (higher CCD). For any non-trivial (`n >= 5`) acyclic graph, RACD ≤ `0.6`. Guide example with 6 components: CCD 18, ACD 3.0, RACD 0.5, NCCD 1.29.

```java
LakosMetrics metrics = ArchitectureMetrics.lakosMetrics(components);
metrics.getCumulativeComponentDependency();          // CCD
metrics.getAverageComponentDependency();             // ACD
metrics.getRelativeAverageComponentDependency();     // RACD
metrics.getNormalizedCumulativeComponentDependency(); // NCCD
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Robert C. Martin: component dependency metrics

Components must contain classes (needs abstract classes).
- **Ce** (efferent): outgoing dependencies to other components.
- **Ca** (afferent): incoming dependencies from other components.
- **I** = `Ce / (Ca + Ce)`.
- **A** = `num(abstract_classes) / num(all_classes)`. **ArchUnit difference**: only **public** classes are counted for A, because only visible classes affect coupling.
- **D** = `| A + I - 1 |`, distance from the main sequence between `(A=1, I=0)` and `(A=0, I=1)`.

```java
ComponentDependencyMetrics metrics = ArchitectureMetrics.componentDependencyMetrics(components);
metrics.getEfferentCoupling("com.example.component");
metrics.getAfferentCoupling("com.example.component");
metrics.getInstability("com.example.component");
metrics.getAbstractness("com.example.component");
metrics.getNormalizedDistanceFromMainSequence("com.example.component");
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Dowalil: visibility metrics

Information hiding: visible vs hidden elements.
- **RV** = `num(visible_elements) / num(all_elements)` per component.
- **ARV**: average of all RV.
- **GRV** = `num(visible_elements) / num(all_elements)` over all components.

```java
VisibilityMetrics metrics = ArchitectureMetrics.visibilityMetrics(components);
metrics.getRelativeVisibility("com.example.component");
metrics.getAverageRelativeVisibility();
metrics.getGlobalRelativeVisibility();
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)
