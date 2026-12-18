# Instanto TeaVM

Instanto TeaVM is the shared home for the small additions and fixes that our
Java applications need when TeaVM compiles them for the browser. Keeping these
here means applications can use the same tested implementation instead of
carrying their own copies of TeaVM classes.

It provides five things:

| Module | What it does | When to use it |
| --- | --- | --- |
| `instanto-teavm-classlib` | Supplies missing Java methods and corrects some handling of Unicode characters, of `ConcurrentHashMap` (including `newKeySet()` and its `KeySetView`) of `UUID.randomUUID()`, of seeded `Random.nextInt(bound)` and of `PriorityQueue` removal, and adds `String.format`'s scientific conversions. | Code compiled by TeaVM needs `String.lines()`, `Collection.parallelStream()`, `java.io.CharConversionException`, `Character.getDirectionality()`, the code-point corrections, `ConcurrentHashMap.computeIfAbsent`/`computeIfPresent` leaving a key unmapped when the function returns `null`, `UUID.randomUUID()` on pages served over plain HTTP from addresses other than localhost, the `%e`, `%E`, `%g` and `%G` conversions of `String.format`, `Random.nextInt(bound)` giving the JDK's sequence for a seed, or a `PriorityQueue` that stays ordered after `remove(Object)` and iterator removal. |
| `instanto-teavm-onejar` | Leaves the JVM-only side of OneJar libraries out of TeaVM builds: it empties their JVM classes and drops their JVM `ServiceLoader` providers. | A library ships its JVM and TeaVM code in one JAR, marked with the OneJar annotations. Applied by `instanto-teavm-pom` to every build, next to the classlib. |
| `instanto-teavm-extensions` | Makes ordinary JUnit rules work in compiled tests, and can detect unsafe ThreadLocal access from browser callbacks. | TeaVM tests use JUnit rules. Enable callback diagnostics separately when wanted. |
| `instanto-teavm-core-patch` | Corrects compiler faults in virtual dispatch across Java access levels and package boundaries, and in optimised JavaScript where a catch handler that throws escapes its enclosing try. | Applied by `instanto-teavm-pom` to every build; opt out with `-Dinstanto.teavm.stockCompiler`. |
| `instanto-teavm-jso-patch` | Corrects two TeaVM faults in calls to JavaScript: calls to `@JSTopLevel` functions, such as `Window.setTimeout`, made on `null` in optimised JavaScript, and Java callbacks in arrays or varargs reaching JavaScript as objects rather than functions. It also passes boxed numbers and booleans to JavaScript as plain numbers and booleans, as GWT does, instead of as Java objects. | Applied with the core patch. |

The supported baseline is **TeaVM 0.17.0 with Java 21**. Versions follow
TeaVM's: 0.17.0-SNAPSHOT is built against TeaVM 0.17.0. Applications keep
using TeaVM's standard Maven plugin.

## Choose only what you need

The organisation's `io.instanto:instanto-teavm-pom`, maintained in
[instanto-poms](https://github.com/instanto-io/instanto-poms), manages the
versions. A project that inherits it gets the classlib and the compiler
patches in every module, so nothing it compiles with TeaVM needs to declare
them. Inheriting it does not install the JUnit extensions or start a TeaVM
compilation.

A project that cannot inherit the POM adds the classlib artifact to the
module whose Java code TeaVM compiles:

```xml
<dependency>
  <groupId>io.instanto</groupId>
  <artifactId>instanto-teavm-classlib</artifactId>
  <scope>provided</scope>
</dependency>
```

Use `test` scope instead when only compiled tests need it. TeaVM discovers
the plugin automatically; it adds methods to TeaVM's own classes rather than
putting replacement `TString` or `TCharacter` classes first on the classpath.
Missing-method additions step aside when upstream provides the method.
The existing-method code-point corrections always apply and need revalidation
on a compiler upgrade. Directionality is an approximation, not a complete
Unicode bidi implementation.

For JUnit rules, declare the extensions **before
`org.teavm:teavm-junit`**, including before a dependency that brings it in
transitively:

```xml
<dependency>
  <groupId>io.instanto</groupId>
  <artifactId>instanto-teavm-extensions</artifactId>
  <scope>test</scope>
</dependency>
```

ThreadLocal diagnostics are **off by default**. They detect access without
a Java execution context; they do not repair or propagate that context.
See [configuration and implementation details](docs/implementation.md) for
enabling them in an application or test suite.

## OneJar libraries

A OneJar library keeps portable code, JVM-only code and TeaVM-only code in
one JAR. Its packages are marked with the annotations from
[`sarto-onejar-api`](https://github.com/instanto-io/sarto-onejar), and its
annotation processor writes an index of them to
`META-INF/sarto/target-platforms.properties`. That index is the only link to
OneJar: `instanto-teavm-onejar` reads it and has no other dependency.

With the module on its classpath, every TeaVM compile and compiled test:

- empties each class the indexes mark as JVM-only, removing its supertypes,
  fields and methods, so TeaVM never meets the JVM APIs it uses, even when it
  looks for every implementation of an interface;
- leaves the JVM-only providers out of `ServiceLoader`, so a library can list
  a JVM and a TeaVM provider in the same `META-INF/services` file.

Without an index it changes nothing. Two libraries that mark the same package
or class for different platforms fail the build, naming both. Turn it off with
the TeaVM property or system property `instanto.teavm.onejar=false`; the
`ServiceLoader` filter reads only the system property. A project that cannot
inherit `instanto-teavm-pom` adds the module itself:

```xml
<dependency>
  <groupId>io.instanto</groupId>
  <artifactId>instanto-teavm-onejar</artifactId>
  <scope>provided</scope>
</dependency>
```

## What is packaged and what is still a proposal

The classlib, OneJar and extensions modules are normal artifacts. The virtual-dispatch,
nested-try, global call, callback array and boxed-value patches replace TeaVM
compiler classes, and every build that inherits `instanto-teavm-pom` uses them
unless it opts out.
The JSBody name-capture fix is retained under `upstream-fixes` as a review
proposal; normal builds do not apply it. The other drafts there are fixed in
TeaVM 0.17.0. Their reproducers and patches are
centralised here so they can be reviewed and submitted upstream independently.
[`teavm-issues`](teavm-issues/README.md) lists every TeaVM fault this repository
fixes or works around, its state upstream, and drafts of the reports still to file.

GWT, Elemental and JSInterop adaptation remains in
[teavm-compat](https://github.com/instanto-io/teavm-compat).
The old TeaVM 0.15 suppressed-exception workaround is
[retired reference source](legacy/README.md); TeaVM 0.16 and later fix it.

## Build and adopt

Run the JVM and browser verification with Java 21, Maven and Chromium:

```sh
mvn -Pteavm-browser-tests -Dspotless.skip=true \
  -Dinstanto.teavm.threadLocalChecks=true clean verify
```

[The detailed guide](docs/implementation.md) explains the JavaScript/Wasm GC
matrix, standalone consumers, compiler proposals and limitations.
[JUnit support](docs/junit-support.md) describes supported rule types and ordering.

The organisation parent supplies JaCoCo coverage reporting. After the build,
each tested module has `target/site/jacoco/jacoco.xml` for Sonar and an HTML report
in the same directory. For extensions, open
`instanto-teavm-extensions/target/site/jacoco/index.html`. This measures JVM
execution, including compiler extensions exercised while compiling browser tests;
it does not measure the generated JavaScript or Wasm executing in Chrome.

Publish `instanto-poms` first, then this repository, then its consumers.
Moving from `teavm-rule-support`, `teavm-classlib-support` or
`teavm-classlib-compat`? See [the migration guide](docs/consumer-migration.md).

## Quality

SpotBugs runs on every build. High-priority findings fail the build, and all findings are included in the workflow summary. SonarQube analysis runs on `main` against the organisation's private instance; maintainers see the gate, coverage and issue counts in the workflow summary. The Sonar quality gate is advisory, so a snapshot still publishes when only that gate fails.

See [Actions](https://github.com/instanto-io/instanto-teavm/actions) for the latest verification and quality summary.

