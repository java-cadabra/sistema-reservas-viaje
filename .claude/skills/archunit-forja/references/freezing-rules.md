# Freezing rules: FreezingArchRule and the ViolationStore

Read this when you introduce rules into a code base with many existing violations, configure where frozen violations are stored, decide CI settings (`allowStoreCreation`, `allowStoreUpdate`), refreeze, or plug in a custom `ViolationStore` or `ViolationLineMatcher`. For one-off regex ignores see `archunit_ignore_patterns.txt` in `references/lang-api-and-rule-text.md`.

## Contents
- [How it works](#how-it-works)
- [Store configuration](#store-configuration)
- [Refreeze](#refreeze)
- [Custom ViolationStore](#custom-violationstore)
- [Custom ViolationLineMatcher](#custom-violationlinematcher)
- [Beyond the ArchUnit guide](#beyond-the-archunit-guide)

## How it works

```java
ArchRule rule = FreezingArchRule.freeze(classes().should()./*complete ArchRule*/);
```

- `FreezingArchRule` records the existing violations in a `ViolationStore`.
- First run: all violations are stored as the current state. Later runs **report only new violations** and ignore known ones.
- When violations are fixed, the stored violations are **reduced automatically**, so they cannot come back unnoticed.
- By default **line numbers are ignored**: a violation that only moved to another line still counts as known.

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Store configuration

The default `ViolationStore` is plain text files, meant to be committed to version control to track progress. All keys go in `archunit.properties` and can be overridden with `-Darchunit.<key>=<value>`.

| Key | Default | Meaning |
|---|---|---|
| `freeze.store.default.path` | (not stated in the guide) | location of the text store, e.g. `/some/path/in/a/vcs/repo` |
| `freeze.store.default.allowStoreCreation` | **`false`** | must be `true` to **create** a new violation store |
| `freeze.store.default.allowStoreUpdate` | `true` | `false` forbids **updating** the stored violations of frozen rules |
| `freeze.refreeze` | `false` | `true`: store the current violations and report success |
| `freeze.store` | text store | fully qualified name of a custom `ViolationStore` |
| `freeze.store.<prop>` | — | properties passed to the custom store's `initialize(props)` |
| `freeze.lineMatcher` | ignores line numbers | fully qualified name of a custom `ViolationLineMatcher` |

```properties
freeze.store.default.path=/some/path/in/a/vcs/repo
# must be set to true to allow the creation of a new violation store; default is false
freeze.store.default.allowStoreCreation=true
# can be set to false to forbid updates of the violations stored for frozen rules; default is true
freeze.store.default.allowStoreUpdate=false
```

CI guidance from the guide: a CI build should probably **never create** a new store but operate on an existing one. Keep `allowStoreCreation` off in the committed config and enable it only where the store is meant to be created, e.g.:

```
-Darchunit.freeze.store.default.allowStoreCreation=true
```

(Advice, not from the guide) Usual workflow: create the store where creation is allowed (e.g. locally), commit it, and let CI run with creation disallowed.

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Refreeze

`freeze.refreeze=true` (default `false`): the store is simply updated with the current state and the result is **success** — effectively as if the rules had never been frozen. Use it when the current violations are consciously accepted, or when the format of some violations has changed. (Advice, not from the guide) Do not leave it on permanently.

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Custom ViolationStore

Implement `com.tngtech.archunit.library.freeze.ViolationStore` (e.g. to store violations in a database) and configure it either programmatically or via properties:

```java
FreezingArchRule.freeze(rule).persistIn(customViolationStore);
```

```properties
freeze.store=fully.qualified.name.of.MyCustomViolationStore
freeze.store.propOne=valueOne
freeze.store.propTwo=valueTwo
```

`ViolationStore.initialize(props)` is then called with `propOne=valueOne` and `propTwo=valueTwo` (the `freeze.store.` prefix stripped).

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Custom ViolationLineMatcher

The `ViolationLineMatcher` decides which stored line corresponds to an actual violation. The default **ignores line numbers and the numbers of anonymous classes or lambda expressions**, and counts lines as equivalent when all other details match.

```java
FreezingArchRule.freeze(rule).associateViolationLinesVia(customLineMatcher);
```

```properties
freeze.lineMatcher=fully.qualified.name.of.MyCustomLineMatcher
```

Source: https://www.archunit.org/userguide/html/000_Index.html#_the_library_api (ArchUnit 1.5.1)

## Beyond the ArchUnit guide
- (From memory, not in the guide) The default text store lives in a folder `archunit_store` relative to the working directory when `freeze.store.default.path` is not set, with one file per frozen rule plus a `stored.rules` index keyed by the rule description. Changing a rule's description (`as(..)`, `because(..)`) therefore makes it a different stored rule. Verify against your files.
- (From memory) With `allowStoreCreation=false` and no existing store, the frozen rule fails with an exception explaining that store creation is not allowed.
