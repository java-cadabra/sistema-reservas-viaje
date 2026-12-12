# Lang API: writing rules, rule text, empty should, ignoring violations

Read this when you write `classes()`/`noClasses()`/member rules, custom `DescribedPredicate`/`ArchCondition`, combine predicates, choose between `because(..)` and `as(..)`, set a rule's priority, hit "should-part evaluated against an empty set", or ignore known violations with `archunit_ignore_patterns.txt`.

## Contents
- [Class rules](#class-rules)
- [Member rules](#member-rules)
- [Custom predicates and conditions](#custom-predicates-and-conditions)
- [Predefined predicates and conditions](#predefined-predicates-and-conditions)
- [Rules about custom concepts](#rules-about-custom-concepts)
- [Rule text: because() vs as()](#rule-text-because-vs-as)
- [Priority](#priority)
- [Empty should: failOnEmptyShould and allowEmptyShould](#empty-should-failonemptyshould-and-allowemptyshould)
- [Ignoring violations: archunit_ignore_patterns.txt](#ignoring-violations-archunit_ignore_patternstxt)
- [Typical checks](#typical-checks)

## Class rules

Entry point: `com.tngtech.archunit.lang.syntax.ArchRuleDefinition` (static imports `classes`, `noClasses`, …). Form: `classes that ${PREDICATE} should ${CONDITION}`.

```java
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

ArchRule rule = noClasses()
    .that().resideInAPackage("..service..")
    .should().accessClassesThat().resideInAPackage("..controller..");
rule.check(importedClasses);   // not needed with @ArchTest
```

Failure: an `AssertionError` with the full rule text and **every** violation with class and line:

```
java.lang.AssertionError: Architecture Violation [Priority: MEDIUM] -
Rule 'no classes that reside in a package '..service..'
should access classes that reside in a package '..controller..'' was violated (1 times):
Method <some.pkg.service.SomeService.callController()>
calls method <some.pkg.controller.SomeController.execute()>
in (SomeService.java:14)
```

Combine with `.or()` / `.and()` in the `that` part and `.orShould()` / `.andShould()` in the `should` part:

```java
noClasses()
    .that().resideInAPackage("..service..")
    .or().resideInAPackage("..persistence..")
    .should().accessClassesThat().resideInAPackage("..controller..")
    .orShould().accessClassesThat().resideInAPackage("..ui..");
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_lang_api (ArchUnit 1.5.1)

## Member rules

`ArchRuleDefinition` also offers `members()`, `fields()`, `methods()`, `codeUnits()`, `constructors()` and the negations `noMembers()`, `noFields()`, `noMethods()`, etc.

```java
ArchRule rule = ArchRuleDefinition.methods()
    .that().arePublic()
    .and().areDeclaredInClassesThat().resideInAPackage("..controller..")
    .should().beAnnotatedWith(Secured.class);
```

A "code unit" is a method, a constructor or a static initializer.

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_lang_api (ArchUnit 1.5.1)

## Custom predicates and conditions

```java
DescribedPredicate<JavaClass> haveAFieldAnnotatedWithPayload =
    new DescribedPredicate<JavaClass>("have a field annotated with @Payload") {
        @Override
        public boolean test(JavaClass input) {
            return /* iterate fields and check for @Payload */;
        }
    };

ArchCondition<JavaClass> onlyBeAccessedBySecuredMethods =
    new ArchCondition<JavaClass>("only be accessed by @Secured methods") {
        @Override
        public void check(JavaClass item, ConditionEvents events) {
            for (JavaMethodCall call : item.getMethodCallsToSelf()) {
                if (!call.getOrigin().isAnnotatedWith(Secured.class)) {
                    String message = String.format("Method %s is not @Secured", call.getOrigin().getFullName());
                    events.add(SimpleConditionEvent.violated(call, message));
                }
            }
        }
    };

classes().that(haveAFieldAnnotatedWithPayload).should(onlyBeAccessedBySecuredMethods);
```

The descriptions build the rule text: `classes that have a field annotated with @Payload should only be accessed by @Secured methods`. Note `DescribedPredicate#test` (not `apply`) and `ArchCondition#check(item, events)` reporting with `SimpleConditionEvent.violated(..)`.

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_lang_api (ArchUnit 1.5.1)

## Predefined predicates and conditions

- Predicates live in an inner class `Predicates` of the type they target: `JavaClass.Predicates.simpleName(String)`, `JavaClass.Predicates.assignableTo(..)`, `JavaClass.Predicates.type(..)`. Shared properties have their own interface: `HasName.Predicates.name(String)` works for classes and methods.
- Join with `predicate.and(other)` / `predicate.or(other)`. They accept `DescribedPredicate<? super T>`, `T` being the type of the **first** predicate:

```java
HasName.Predicates.name("").and(JavaClass.Predicates.type(Serializable.class));  // does NOT compile
JavaClass.Predicates.type(Serializable.class).and(HasName.Predicates.name(""));  // compiles
DescribedPredicate<JavaClass> name = HasName.Predicates.name("").forSubtype();   // compiles
name.and(JavaClass.Predicates.type(Serializable.class));
```

- Predefined conditions are all in `ArchConditions` and combine with `or`/`and`:

```java
ArchCondition<JavaClass> callEquals = ArchConditions.callMethod(Object.class, "equals", Object.class);
ArchCondition<JavaClass> callEqualsOrHashCode = callEquals.or(ArchConditions.callMethod(Object.class, "hashCode"));
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_lang_api (ArchUnit 1.5.1)

## Rules about custom concepts

Every rule is based on a `ClassesTransformer` that turns `JavaClasses` into the rule's input (identity for `classes()`). For other concepts (packages, business modules…) write one and use `all(..)`:

```java
ClassesTransformer<JavaPackage> packages = new AbstractClassesTransformer<JavaPackage>("packages") {
    @Override
    public Iterable<JavaPackage> doTransform(JavaClasses classes) {
        Set<JavaPackage> result = new HashSet<>();
        classes.getDefaultPackage().traversePackageTree(alwaysTrue(), new PackageVisitor() {
            @Override
            public void visit(JavaPackage javaPackage) { result.add(javaPackage); }
        });
        return result;
    }
};
all(packages).that(containACoreClass()).should(...);
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_lang_api (ArchUnit 1.5.1)

## Rule text: because() vs as()

- `.because("...")` **appends the reason** to the generated rule text. Use it for rules that are not common knowledge (the guide calls documenting the reason good practice).
- `.as("...")` **replaces the whole description** — use it when the generated text (e.g. many joined predicates/conditions) does not convey the intent.

```java
classes().that(haveAFieldAnnotatedWithPayload).should(onlyBeAccessedBySecuredMethods)
    .because("@Secured methods will be intercepted, checking for increased privileges " +
             "and obfuscating sensitive auditing information");

classes().that(haveAFieldAnnotatedWithPayload).should(onlyBeAccessedBySecuredMethods)
    .as("Payload may only be accessed in a secure way");
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_lang_api (ArchUnit 1.5.1)

## Priority

Most `ArchRuleDefinition` entry points create rules with `Priority.MEDIUM`. Other priorities:

```java
ArchRule rule = ArchRuleDefinition.priority(Priority.LOW).noClasses() // ...
// → java.lang.AssertionError: Architecture Violation [Priority: LOW] - Rule 'no classes ...
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_lang_api (ArchUnit 1.5.1)

## Empty should: failOnEmptyShould and allowEmptyShould

**By default ArchUnit fails a rule whose should-part is evaluated against an empty set of classes.** Reason: `classes().that().resideInAPackage("com.myapp.old").should()...` would silently pass forever after `old` is renamed to `newer`.

To allow it:
- **One rule**: `classes().that()...should()...allowEmptyShould(true)` (`ArchRule.allowEmptyShould(..)`).
- **Globally**: `archRule.failOnEmptyShould=false` in `archunit.properties` (or `-Darchunit.archRule.failOnEmptyShould=false`).

Prefer the per-rule switch: the global one brings back rules that check nothing.

Source: https://www.archunit.org/userguide/html/000_Index.html#_advanced_configuration (ArchUnit 1.5.1)

## Ignoring violations: archunit_ignore_patterns.txt

For legacy code, besides narrowing the `that(..)` clause, put a file `archunit_ignore_patterns.txt` in the **root of the classpath** (e.g. `src/test/resources`). Each line is a **regular expression** matched against reported violation messages; matching violations are ignored, and a rule whose violations are all ignored **passes**. Lines starting with `#` are comments.

```
# There are many known violations where LegacyService is involved; we'll ignore them all
.*some\.pkg\.LegacyService.*
```

Escape the dots; it applies to all rules. For a baseline that shrinks as violations are fixed, see `references/freezing-rules.md`.

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_lang_api (ArchUnit 1.5.1)

## Typical checks

```java
noClasses().that().resideInAPackage("..source..")
    .should().dependOnClassesThat().resideInAPackage("..foo..");

classes().that().resideInAPackage("..foo..")
    .should().onlyHaveDependentClassesThat().resideInAnyPackage("..source.one..", "..foo..");

classes().that().haveNameMatching(".*Bar")
    .should().onlyHaveDependentClassesThat().haveSimpleName("Bar");

classes().that().haveSimpleNameStartingWith("Foo").should().resideInAPackage("com.foo");

classes().that().implement(Connection.class).should().haveSimpleNameEndingWith("Connection");

classes().that().areAssignableTo(EntityManager.class)
    .should().onlyHaveDependentClassesThat().resideInAnyPackage("..persistence..");

classes().that().areAssignableTo(EntityManager.class)
    .should().onlyHaveDependentClassesThat().areAnnotatedWith(Transactional.class);

classes().that().resideInAPackage("..service..")
    .should().onlyBeAccessed().byAnyPackage("..controller..", "..service..");
```

Layer and cycle checks: `references/architectures-slices-modules.md`.

Source: https://www.archunit.org/userguide/html/000_Index.html#_what_to_check (ArchUnit 1.5.1)
