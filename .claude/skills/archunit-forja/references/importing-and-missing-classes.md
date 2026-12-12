# Importing classes and dealing with missing classes

Read this when you import classes with `ClassFileImporter`, filter them with `ImportOption`, wonder why a rule does not see a superclass or annotation (stubs), tune how missing classes are resolved (`resolveMissingDependenciesFromClassPath`, `classResolver`, resolution iterations), or use `reflect()`.

## Contents
- [ClassFileImporter](#classfileimporter)
- [ImportOption and Location](#importoption-and-location)
- [Missing classes and stubs](#missing-classes-and-stubs)
- [Configuring the resolution](#configuring-the-resolution)
- [Resolution iterations](#resolution-iterations)
- [Domain objects, reflection and the classpath](#domain-objects-reflection-and-the-classpath)

## ClassFileImporter

```java
JavaClasses classes = new ClassFileImporter().importPackages("com.mycompany.myapp"); // depends on the classpath
JavaClasses all     = new ClassFileImporter().importClasspath();
JavaClasses byPath  = new ClassFileImporter().importPath("/some/path/to/classes");     // independent of the classpath
JavaClass clazz = classes.get(Object.class);
```

The import is independent of the classpath: locations can also be URLs or JAR files. `JavaClasses` is a collection of `JavaClass`, each one an imported class file.

Source: https://www.archunit.org/userguide/html/000_Index.html#_getting_started (ArchUnit 1.5.1)

## ImportOption and Location

An `ImportOption` decides, per `Location`, whether to import it. A `Location` is basically a URI — a file or a JAR URI:
- `file:///home/dev/my/project/target/classes/some/Thing.class`
- `jar:file:///home/dev/.m2/repository/some/things.jar!/some/Thing.class`

```java
ImportOption ignoreTests = new ImportOption() {
    @Override
    public boolean includes(Location location) {
        return !location.contains("/test/"); // ignore any URI that contains '/test/'
    }
};
JavaClasses classes = new ClassFileImporter().withImportOption(ignoreTests).importClasspath();
```

Predefined options for the two common cases (typical Maven/Gradle layouts):

```java
new ClassFileImporter()
    .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
    .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
    .importClasspath();
```

With JUnit, the same options go into `@AnalyzeClasses(importOptions = {DoNotIncludeTests.class, DoNotIncludeJars.class})`, and so does your own `ImportOption` implementation (`references/installation-and-junit.md`).

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_core_api (ArchUnit 1.5.1)

## Missing classes and stubs

Classes inside the import often reference classes **outside** it (for instance `Object` when the JDK is not imported). Behaviour:

- **Default**: ArchUnit searches the **classpath** for each missing class and, if found, imports it — so its interfaces, annotations, etc. are known during rule evaluation. Cost: performance.
- **Stub**: alternatively ArchUnit can be configured to create a stub `JavaClass` holding only what is known from the referring code (fully qualified name, the method called…). A stub **lacks** superclasses, annotations and other details only the bytecode gives. Stubs are also created when ArchUnit **cannot determine the location** of a missing class on the classpath.

Consequence: a rule like "classes that are annotated with X" or "assignable to Y" may silently miss classes that were only stubbed.

Access targets: a `JavaFieldAccess` has a `FieldAccessTarget`, not a `JavaField`, because the bytecode records the access against the referenced class (e.g. a field actually declared in its superclass). When resolved (e.g. via `getAccessesToSelf()`), a target can resolve to **zero** members (the declaring class was not imported) or, for method calls, to **several** (diamond: `C.targetMethod()` with `C` implementing `A` and `B` resolves to both `A.targetMethod()` and `B.targetMethod()`). Methods always say **fromSelf** or **toSelf**; "to self" needs the whole graph.

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_core_api (ArchUnit 1.5.1)

## Configuring the resolution

In `archunit.properties` (classpath root; override with `-Darchunit.<key>=...`):

```properties
# never resolve missing classes from the classpath (stub them all)
resolveMissingDependenciesFromClassPath=false
```

Resolve only some packages from the classpath, stub everything else:

```properties
classResolver=com.tngtech.archunit.core.importer.resolvers.SelectedClassResolverFromClasspath
classResolver.args=some.pkg.one,some.pkg.two
```

Custom resolution (e.g. classes not on the classpath): implement `com.tngtech.archunit.core.importer.resolvers.ClassResolver` and configure `classResolver=some.pkg.MyCustomClassResolver`. If it needs arguments, give it a **public constructor with one `List<String>` argument** and set `classResolver.args=myArgOne,myArgTwo`. For details the guide points to the sources of `SelectedClassResolverFromClasspath`.

Override from the command line: `-Darchunit.resolveMissingDependenciesFromClassPath=false`.

Source: https://www.archunit.org/userguide/html/000_Index.html#_advanced_configuration (ArchUnit 1.5.1)

## Resolution iterations

The importer distinguishes these kinds of import dependencies, each with a maximum number of iterations to follow:

| Property (`archunit.properties`) | Kind | Default |
|---|---|---|
| `import.dependencyResolutionProcess.maxIterationsForMemberTypes` | member types (field type, method parameter type…) | `1` |
| `import.dependencyResolutionProcess.maxIterationsForAccessesToTypes` | accesses to types (calls, caught exceptions…) | `1` |
| `import.dependencyResolutionProcess.maxIterationsForSupertypes` | superclasses and implemented interfaces | `-1` |
| `import.dependencyResolutionProcess.maxIterationsForPermittedSubclasses` | permitted subclasses of sealed types | `-1` |
| `import.dependencyResolutionProcess.maxIterationsForEnclosingTypes` | outer classes of nested classes | `-1` |
| `import.dependencyResolutionProcess.maxIterationsForAnnotationTypes` | annotation types, including annotation parameters | `-1` |
| `import.dependencyResolutionProcess.maxIterationsForGenericSignatureTypes` | types in generic signatures (`List` and `String` for `List<String>`) | `-1` |

Meaning of the values:
- `n`: follow that kind `n` steps. Example with member types = `2`: `A` has a field of type `B`, which has a field of type `C` → run 1 resolves `B`, run 2 resolves `C`.
- **Negative (e.g. `-1`)**: do not stop until all types of that kind are resolved (e.g. `Map<?, List<? extends String>>` → `Map`, `List`, `String`).
- **`0`**: disables automatic resolution of that kind → types partially imported or stubbed, with likely incomplete or even **wrong** information (an interface reported as a class, missing annotations).
- Big or negative values can have a **massive performance impact**. The defaults import the class graph of types used directly by members or accesses and cut there, while fully importing the relevant information of those types (supertypes, generic signatures) however many iterations it takes.

Source: https://www.archunit.org/userguide/html/000_Index.html#_advanced_configuration (ArchUnit 1.5.1)

## Domain objects, reflection and the classpath

Most `Java*` objects offer `reflect()` to get the Reflection API object (`javaClass.reflect()` → `Class<?>`, `javaMethod.reflect()` → `Method`). It **throws an exception** if the class is not on the classpath (e.g. imported from a file path). The same applies to typed annotations:

```java
// works without the annotation on the classpath, untyped:
JavaAnnotation<?> annotation = javaClass.getAnnotationOfType("some.pkg.CustomAnnotation");
Object value = annotation.get("value");

// needs the annotation on the classpath:
CustomAnnotation typed = javaClass.getAnnotationOfType(CustomAnnotation.class);
```

ArchUnit's own rule APIs (Lang API) **never rely on the classpath**, so default rules give the same result whether classes came from the classpath or a JAR/folder.

Optional: `enableMd5InClassSources=true` (default off, performance cost) records MD5 sums, read with `javaClass.getSource().get().getMd5sum()`.

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_core_api (ArchUnit 1.5.1)
