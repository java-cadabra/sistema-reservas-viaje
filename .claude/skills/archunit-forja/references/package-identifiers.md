# Package identifiers (`..`, `*`, `(*)`, `(**)`)

Read this whenever you write a package pattern: `resideInAPackage(..)`, `resideInAnyPackage(..)` and their negations, `onlyBeAccessed().byAnyPackage(..)`, `layer(..).definedBy(..)`, `slices().matching(..)`, `modules().definedByPackages(..)`, onion architecture packages, or PlantUML stereotypes. They all delegate to the same `com.tngtech.archunit.core.domain.PackageMatcher`, whose syntax is inspired by AspectJ type patterns and extended with capturing groups.

## Contents
- [Syntax](#syntax)
- [What is matched: the package, not the class](#what-is-matched-the-package-not-the-class)
- [Worked example](#worked-example)
- [Captured groups](#captured-groups)

## Syntax

| Pattern | Meaning |
|---|---|
| `*` | any **non-empty** sequence of characters **without a dot** = exactly **one** package segment |
| `..` | any, **possibly empty**, sequence of characters that may contain dots = **any number of segments, including zero** |
| `(*)` | like `*` (exactly one segment), and **captures** it |
| `(**)` | like `..` (any number of segments), and **captures** them |
| `[a\|b]` | alternation: `a` or `b`; only allowed inside `[...]` or inside a capturing group `(...)` |

Rules of the syntax:
- `(..)` is **not** a valid capturing group — write `(**)`.
- `()` and `[]` cannot be nested inside each other.
- The guide does not list a bare `**` outside parentheses; use `..` for "any number of segments" and `(**)` to capture them.
- No wildcard: exact match. `com.myapp.service` matches only `com.myapp.service`, not its subpackages.
- Because `..` can be empty, `com.myapp..` matches `com.myapp` itself **and** every subpackage; `..service..` matches `service` itself and everything below it.

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_core_api (ArchUnit 1.5.1)

## What is matched: the package, not the class

The identifier is matched against **the package name of a class**, never its fully qualified name. For `com.myapp.service.SomeService` the string tested is `com.myapp.service`.

So `..SomeService` does **not** match the class `SomeService` (it is a class name, not a package segment). To select by class name use name predicates: `haveSimpleName("SomeService")`, `haveNameMatching(".*SomeService")`, `haveSimpleNameEndingWith(..)`.

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_core_api (ArchUnit 1.5.1)

## Worked example

Packages: `com.myapp.controller`, `com.myapp.service`, `com.myapp.service.impl`, `com.myapp.persistence.dao`, `com.myapp.persistence.dao.jpa`.

| Identifier | Matches |
|---|---|
| `com.myapp.service` | `com.myapp.service` only (exact) |
| `com.myapp.*` | `com.myapp.controller`, `com.myapp.service` (exactly one more segment) |
| `com.myapp..` | all five (and `com.myapp` itself) |
| `..service` | `com.myapp.service` only (segment `service` at the end) |
| `..service..` | `com.myapp.service`, `com.myapp.service.impl` |
| `..dao..` | `com.myapp.persistence.dao`, `com.myapp.persistence.dao.jpa` |
| `..impl` | `com.myapp.service.impl` only |
| `com.myapp.(*)` | `com.myapp.controller` (group 1 = `controller`), `com.myapp.service` (group 1 = `service`); deeper packages do not match, `(*)` is a single segment |
| `com.myapp.(*)..` | all five; group 1 = first subpackage below `com.myapp` (`controller`, `service`, `service`, `persistence`, `persistence`) — the typical `slices().matching(..)` pattern |
| `..[service\|controller]..` | `com.myapp.controller`, `com.myapp.service`, `com.myapp.service.impl` |

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_core_api (ArchUnit 1.5.1)

## Captured groups

The segments captured by `(*)` / `(**)` are what slices and modules use as their **identifier** (`references/architectures-slices-modules.md`). Programmatically: `PackageMatcher#match(String)` gives a `PackageMatcher.Result`; `Result#getGroup(int)` returns a group — **1-based**, in the order the groups appear in the pattern.

Slice examples from the guide:
- `..myapp.(*)..` → one slice per first package after `myapp`.
- `..myapp.(**)` → every subpackage of `myapp` is its own slice.
- `..myapp.(**).service..` → slices by the packages between `myapp` and `service`.

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)
