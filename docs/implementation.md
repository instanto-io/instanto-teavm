# Configuration and implementation details

[Start with the overview](../README.md) for what each module provides.

## Compatibility first

Inheriting the parent does not add an extension dependency or execute TeaVM.
Adding the extension enables JUnit support where relevant; an ordinary application
with no reachable JUnit code gets no JUnit runtime code. The ThreadLocal check
is **disabled by default**, and disabling it installs no
transformer, runtime probe, or JavaScript entry wrapper.

The current compatibility baseline is TeaVM **0.17.0**, tested with Java 21. The
artifacts take TeaVM's version number: 0.17.0-SNAPSHOT is built against TeaVM
0.17.0.
The check uses TeaVM runtime and compiler internals; a TeaVM upgrade needs the
browser and consumer tests below. It is a diagnostic option, not an upstream
behaviour change that all consumers must adopt.

## Compiler configuration

The compiler configuration lives in `io.instanto:instanto-teavm-pom`, published
from instanto-poms. An application can inherit it directly or through
a Sarto parent. It manages the standard `org.teavm:teavm-maven-plugin` version, source maps,
copied Java sources and compiler-property mapping. Application parents or
modules declare the compile execution, main class, target, output path, module
format and optimisation level.

Importing the parent as a BOM carries dependency versions only. Maven does not
import plugin configuration through `dependencyManagement`; projects with a
different parent must configure the compiler explicitly.

Sarto-specific transformations and CDI generation stay in their Sarto modules.
Application and hosting parents continue to own entry points, packaging and
deployment. `sarto-async` remains an independent application library.

## How the compiler patches are applied

`instanto-teavm-pom`'s `teavm-compiler-fixes` profile applies
`instanto-teavm-core-patch` and `instanto-teavm-jso-patch` to every build that
inherits the POM. A build opts out with `-Dinstanto.teavm.stockCompiler`:

```sh
mvn -Dspotless.skip=true clean package
# To also run compiled browser tests:
mvn -Pteavm-browser-tests -Dspotless.skip=true clean test
# The same build on the unpatched compiler:
mvn -Dinstanto.teavm.stockCompiler -Dspotless.skip=true clean package
```

These are local compiler patches, not TeaVM plugin hooks: TeaVM constructs the
patched classes directly. Each patch artifact contains the complete upstream
0.17.0 jar with the classes described below recompiled, including their inner
classes. Other upstream class files remain byte-for-byte identical. The upstream
Maven artifact is not overwritten.

The profile adds the core patch to the standard Maven compiler plugin's
dependencies, since the plugin runs TeaVM's core itself. TeaVM loads its JSO
implementation from the project's classpath instead, and does not order that
classpath by declaration, so the JSO patch is a `provided` dependency and the
profile manages `teavm-classlib` without the upstream `teavm-jso-impl`. For
Surefire it supplies the core patch with test scope and excludes the original
`teavm-core` and `teavm-jso-impl` jars from the test classpath, avoiding
reliance on project dependency order. The compiler's other
dependencies still come from upstream TeaVM. This does not add JUnit or Sarto to
application dependencies, change the optimization level, or enable ThreadLocal
checks. BOM imports do not import this profile. The profile rejects a
`teavm.version` other than 0.17.0; a build on another TeaVM version sets
`-Dinstanto.teavm.stockCompiler`. After an upstream fix, build with that property,
clean the generated output, and rerun the regressions before removing a patch.

### Class initialization on exception paths: fixed in 0.17.0

TeaVM 0.16.0 could remove a necessary class initializer from a catch handler, or
from code reached after the catch, so an exception thrown before the first use in
the try block left static references null. TeaVM 0.17.0 includes the same
correction ([konsoletyper/teavm#1289](https://github.com/konsoletyper/teavm/pull/1289)),
so the core patch no longer replaces `ClassInitElimination`. Its nine browser
tests, covering object and enum values, computed primitives, boxed Boolean, helper
inlining, nested catch/finally and initialization timing, stay as regressions.

## Virtual method selection patch

A private subclass method cannot override an instance method in its superclass.
Java permits a private method with the same signature as a package-private method
in a superclass from another package. A call compiled against the superclass must
still select the superclass method. Static methods likewise cannot be virtual
overrides. TeaVM's generic implementation lookup, in 0.16.0 and still in 0.17.0, can select either as the
target for a virtual call. The correct base method can then be omitted from the
output, giving a JavaScript `TypeError: ... is not a function`, or optimization can
select the wrong implementation.

The full correction retains the original resolved declaration throughout dependency
analysis and optimization. `VirtualMethodResolver` implements the instance-method
selection rules in [JVMS 5.4.5–5.4.6](https://docs.oracle.com/javase/specs/jvms/se21/html/jvms-5.html#jvms-5.4.5):
private/static candidates do not override, package-private declarations are not
overridden merely by matching signatures in another package, and promotion through
an intermediate public/protected override is transitive. Private resolved methods
select their own declaration; abstract declarations suppress inherited bodies;
default-interface selection retains the maximally specific declaration.

Both dependency analyzers (`VirtualCallConsumer` and `FastVirtualCallConsumer`),
devirtualization, inlining, and class inference use this selection rule. Ordinary
method resolution remains unchanged for direct/private/static calls. Overflow
inference still conservatively over-approximates possible implementations.

Selection alone is insufficient: unrelated methods must also have separate
runtime slots. Package-private dispatch keys include their declaring package;
public/protected slots retain the normal signature. A legitimate override supplies
all inherited slots it implements, including a public method that overrides two
previously independent declarations. JavaScript emission and the C/legacy-Wasm
and WasmGC virtual-table builders and call lookup use these keys. The keys are
internal to dispatch: Java method names, signatures, access levels and reflection
metadata are not rewritten. TeaVM 0.17.0's new Wasm GC code generator,
`WasmCodeGenerator`, looks up virtual-table entries itself rather than through
`WasmGCVirtualCallGenerator`, so it is patched to look them up by slot too;
without that, a call through a package-private slot traps as `unreachable`. The non-minified JavaScript alias provider gives the
reserved internal keys valid, collision-free JavaScript identifiers.

This supersedes the earlier private/static-only correction, which still selected
unrelated protected/public/package-private subclass methods. The standalone access
variants now retain the base implementation for all four subclass access levels.
The application cleanup (one inherited protected final accessor) remains useful.

`VirtualDispatchTeaVmTest` runs 17 cases on the JVM, normal/minified/optimized
JavaScript, and normal/optimized WasmGC. Coverage includes private/static calls,
all cross-package access variants, real same-package/public/protected overrides,
transitive promotion, package re-entry, two independently inherited package
methods, interface implementations/defaults, covariant-return bridges, and mixed
polymorphic receivers. Nine `VirtualMethodResolverTest` cases exercise compiler
models directly, including abstract/default selection, inherited symbolic
references, missing declarations, and both virtual-table implementations. A
binary-compatibility test checks every replacement class against the exact
upstream jar, guarding against changed method/field descriptors (including TeaVM
relocation of HPPC collection types). Together with the existing initialization
regressions, the module has 45 tests.

The consumer fixture independently demonstrates the stock dispatch error
(`expected 12, got 22`) and tests the packaged compiler through the standard Maven
plugin with SIMPLE/ADVANCED/FULL optimization, each with minification on and off.
`src/it/verify-consumer.sh` also retains the stock initialization failure and
exact-version guard. C/legacy-Wasm tables are tested directly. Normal and optimized
C output are also
compiled with Clang and executed on macOS. C call emission, reflection offsets,
and incremental registration use the same dispatch slots; incremental C and
legacy Wasm execution are not part of the runtime matrix.

To include native C tests on macOS, add these options to the browser-test build:

```sh
-Dteavm.junit.c=true \
-Dteavm.junit.c.compiler="$(pwd)/instanto-teavm-core-patch/src/it/compile-c-macos.sh"
```

The compiler option names an executable build script, not the compiler binary.
The script runs inside each generated C test directory.

## Global call patch

TeaVM 0.16.0 and 0.17.0 can compile a call to a `@JSTopLevel` function into a member call
on `null`, so it fails at run time with
`TypeError: Cannot read properties of null (reading 'setTimeout')`. It affects
TeaVM's own `Window.setTimeout`, `setInterval`, `clearTimeout` and the other
top-level browser functions, and any `@JSTopLevel` method an application or
library declares. Only optimised JavaScript is affected, and only where the
surrounding code happens to produce the pattern below, which makes it hard to
predict.

### Where the fault lies

`JSClassProcessor` rewrites a `@JSTopLevel` call into
`JS.invoke(target, "name", arguments...)`. For a plain global, `getCallTarget`
asks `JSValueMarshaller.moduleRef` for the target, and without `@JSModule` that
is a variable holding a null constant. The null stands for "no receiver".

The meaning is only recovered when the JavaScript is written:
`JSNativeInjector` emits a bare `name(arguments)` only if its first argument is
literally the expression `null` (`isNull` tests for a `ConstantExpr`). That
depends on the decompiler folding the single-use null variable into the call.
When an argument needs a conversion that is written as its own statement, such
as a Java lambda becoming a JavaScript function, the null and the method name
are left in variables, `isNull` sees a variable, and the injector writes a
member call:

```js
var$3 = null;
var$4 = "teavmCall";
var$5 = /* lambda converted to a JavaScript function */;
var$3[var$4](otji_JS_function(var$5, "run"));   // TypeError: null receiver
```

So the information that a call is global travels through the optimiser as an
ordinary null value, and the code generator relies on an inlining decision it
does not control. `get` and `set` on top-level properties use the same `isNull`
test. They have not failed in any case tried, because their single argument is
folded into the assignment, but they depend on the same assumption.

### The correction

[`instanto-teavm-jso-patch`](../instanto-teavm-jso-patch) is TeaVM's
`teavm-jso-impl` 0.17.0 with three classes recompiled from
[timer.patch](../upstream-fixes/patches/timer.patch). For a global target,
`JSClassProcessor` now passes a reference to the global function itself and
calls `JS.invokeGlobal`, or `JS.applyGlobal` for varargs. `JSNativeInjector`
writes those as `(0, name)(arguments)`, a plain call whatever the decompiler
does. The `(0, …)` form keeps strict-mode `this` undefined, as a direct global
call does. Module, instance and Wasm GC calls keep their existing paths, and the
other upstream class files are unchanged. The `teavm-compiler-fixes` profile
applies it with the core patch.

### Reproducer

[`TopLevelReceiverTest`](../upstream-fixes/src/test/java/example/TopLevelReceiverTest.java)
uses each kind of `@JSTopLevel` member the same way: a callback captures a Java
collection that is dead after the call. On stock 0.16.0 and 0.17.0 at FULL, four cases fail
with the null receiver: `Window.setTimeout`, `Window.setInterval`, and a declared
global function with and without a result. A varargs function and property reads
and writes, including a property holding a callback, pass on stock and are kept
as guards. `GlobalInvocationTest` checks strict `this`, varargs and instance
receivers. With the patch all pass at SIMPLE, ADVANCED and FULL:

```sh
python3 upstream-fixes/verify.py --teavm-source ../teavm --case timer --stock --level FULL
python3 upstream-fixes/verify.py --teavm-source ../teavm --case timer --level FULL
```

The same tests run against the packaged artifact in
`instanto-teavm-jso-patch`.

## Callback array patch

TeaVM 0.16.0 and 0.17.0 turn a Java lambda into a JavaScript function when it is passed
as a single `@JSFunctor` argument, and turns a returned function back into a
callable functor. It does neither for the elements of an array or varargs
parameter of a functor type. The code compiles without a warning; at run time
JavaScript receives Java objects and fails with `... is not a function`, and
Java receives functions it cannot call. A wrapper for a JavaScript library that
takes several handlers at once, such as a router's
`page(path, requireLogin, loadUser, showUser)`, is the natural way to hit it.

### Where the fault lies

`JSValueMarshaller.wrapArgument` and `unwrapReturnValue` apply the functor
conversion only when the type is the functor interface itself. An array of a
functor type falls through to the general array conversion, which copies the
elements unchanged; a varargs parameter can be passed as the Java array's
backing data without any conversion. TeaVM's answer to a related report,
[konsoletyper/teavm#504](https://github.com/konsoletyper/teavm/issues/504), is
that conversion needs the functor type in the method signature. Here it is in
the signature, as the array's element type.

### The correction

`instanto-teavm-jso-patch` also recompiles `JSValueMarshaller` and `JS` from
[functor-array.patch](../upstream-fixes/patches/functor-array.patch). When an
array's element type is a proper functor, wrapping calls the new
`JS.wrapFunctors`, which makes each element a function exactly as a single
argument is converted, before the by-reference shortcut used for varargs.
Unwrapping calls `JS.unwrapFunctors`, which makes each returned function a
functor. Null elements stay null, and other arrays are unchanged.

### Reproducer

[`FunctorArrayTest`](../upstream-fixes/src/test/java/example/FunctorArrayTest.java)
passes callbacks to an ordinary JavaScript object, so the global call fault does
not interfere. On stock 0.16.0 and 0.17.0, varargs, an array argument, a `@JSBody` array
parameter and a returned array of functions fail on JavaScript and Wasm GC at
SIMPLE and FULL; a single callback passes in both directions. With the patch
all six pass:

```sh
python3 upstream-fixes/verify.py --teavm-source ../teavm --case functor-array --stock --level FULL
python3 upstream-fixes/verify.py --teavm-source ../teavm --case functor-array --level FULL
```

## Functors that come back from JavaScript

A Java object implementing a `@JSFunctor` interface, handed to JavaScript as a
plain `JSObject` and given back, cannot then be passed where the functor is
declared. JavaScript holds TeaVM's wrapper around the Java object. When the value
is cast back to the functor type, TeaVM converts it as if it were a JavaScript
function, producing an object whose method calls something that is not callable;
under Wasm GC, passing that on fails with `Cannot read properties of undefined
(reading 'call')`. teavm-compat's Elemental2 bindings remember each callback this
way, so `JsArray.find` with a Java lambda failed on TeaVM 0.17.0.

`instanto-teavm-jso-patch` adds `JSFunctors`. Converting a value to a functor
object converts only a JavaScript function and passes anything else on unchanged;
converting a functor to a function passes a JavaScript function on unchanged and
gives TeaVM's conversion the wrapper it expects for a Java object.
[`FunctorRoundTripTest`](../instanto-teavm-jso-patch/src/test/java/io/instanto/teavm/jso/FunctorRoundTripTest.java)
covers a single functor and an array of them, on JavaScript and Wasm GC; stock
0.16.0 and 0.17.0 fail it on Wasm GC.

## Boxed values at the JavaScript boundary

Stock TeaVM passes a `Double`, `Integer`, `Boolean` or other box to
JavaScript as the Java object itself, wherever it goes: method and constructor
arguments, fields, `@JSBody` parameters, callback results, array elements and
values declared `Object`. JavaScript then receives something that is not a
number, and three.js, for example, renders nothing. In the other direction, a
JavaScript number read through a generic type such as `JSPromise<Double>` or
`JSArrayReader<Double>` cannot be cast to `Double`.

This is TeaVM's design rather than a fault, so it is not proposed upstream.
TeaVM's author confirms it in
[konsoletyper/teavm#1136](https://github.com/konsoletyper/teavm/discussions/1136):
anything other than a string or a JavaScript type crosses as a Java object, so
that, for example, a promise can resolve with a Java value, and conversion
happens only where the signature names the type. It is a problem for code
written for GWT, where `Double` and `Boolean` are JavaScript numbers and
booleans, and for JsInterop libraries that declare native members with box
types.

### What changes

`instanto-teavm-jso-patch` recompiles `JSValueMarshaller` and
`JSClassProcessor` and adds `JSBoxes`:

- **A box type is declared** (`Double`, `Float`, `Integer`, `Short`, `Byte`,
  `Number` or `Boolean`, or a one-dimensional array of one): any numeric box
  crosses as a JavaScript number and a `Boolean` as a boolean. A result is
  read back as the declared box, with `undefined` as `null`. A `Long` or other
  `Number` in a `Number` slot stays a Java object, as before. This goes further
  than GWT, which passes only `Double` and `Boolean` as primitives, so that a
  native member declared with `Integer` or `Float` receives a number.
- **`Object` is declared**: a `Double` or `Boolean` crosses as a primitive, as
  in GWT. Other values are unchanged. In particular an `Integer` stays a Java
  object, so a `JSArray<Integer>` still gives back the same `Integer`.
- **A cast to a box type, or an `instanceof` test for `Double`, `Number` or
  `Boolean`**: a JavaScript number or boolean, whether still a raw JavaScript
  value or held in TeaVM's wrapper, becomes the box first. So a Java `Double`
  that went into a `JSArray<Double>` or `JSPromise<Double>` as a number comes
  back as a `Double`, and so does a number that JavaScript produced. A cast to
  `Integer` and the other boxes converts a JavaScript number too.

A value read through a generic type and used without a cast, for example
passed straight to `Object.equals`, is still TeaVM's wrapper around the
JavaScript number. Casting it, or assigning it to a box type, converts it. A
`Double` or `Boolean` that goes through JavaScript comes back equal to the
original but not the same object, so only a comparison with `==` notices.
`JSNumber`, `JSBoolean` and other JavaScript types read and cast exactly as
before.

Build with `-Dinstanto.teavm.stockCompiler` to keep TeaVM's own behaviour.

### Tests

[`BoxedValuesTest`](../instanto-teavm-jso-patch/src/test/java/io/instanto/teavm/jso/BoxedValuesTest.java)
covers constructor and method arguments, fields, `Object` values, arrays and
varargs, results, round trips through `JSArray`, JavaScript values read
through generic types, callbacks and `@JSBody` parameters, on JavaScript and
Wasm GC. It also checks that `JSNumber` reads, `Long` values and `Integer`
values declared `Object` are unchanged.

## Nested try statements in JavaScript

TeaVM 0.17.0's optimised JavaScript can lose an exception thrown by a catch
handler. When a try statement directly contains another, TeaVM writes both as one
`try` whose `catch` tests each exception type in turn. That puts the inner handler
outside the outer try, so if the inner handler throws, the outer handler never
sees it:

```java
try {
  try {
    operation();
    return 200;
  } catch (NumberFormatException inner) {
    operation();      // throws again
    return 400;
  }
} catch (Exception outer) {
  return 500;         // expected; 0.17.0 lets the exception escape instead
}
```

The program TeaVM optimises is correct: the inner handler's block keeps its own
handler. The fault is in how the JavaScript is written, so Wasm GC is not affected.
TeaVM 0.16.0 fails other shapes of the same code, depending on what is inlined,
and the current upstream main branch fails the same cases as 0.17.0.

`instanto-teavm-core-patch`'s `StatementRenderer` still writes nested try
statements as one when the inner handler cannot throw, that is when it only
assigns constants or variables, breaks or continues. Otherwise the inner try stays
nested inside the outer one. [`NestedTryTeaVmTest`](../instanto-teavm-core-patch/src/test/java/io/instanto/teavm/NestedTryTeaVmTest.java)
covers a handler that returns after throwing, one that carries on after throwing,
and one that only assigns, on JavaScript and Wasm GC.

The Wasm GC fault where a method that suspends held a value known never to be
null (`uninitialized non-defaultable local`) is fixed in TeaVM 0.17.0 by its new
Wasm GC code generator, so no patch is carried for it;
`SuspendingMethodLocalsTeaVmTest` stays as a regression.

## Devirtualization during inlining

At full optimisation TeaVM's inliner turns a virtual call into a direct one when
its own class inference finds one implementation. In 0.17.0 and on main that
inference can name the wrong method. sarto-config's `ConfigValues.convertNumber`
calls `value.toString()` and, in one branch, returns `value` unchanged. Some
callers pass arrays, so the call became a direct call to `Enum.toString()`, and
Wasm GC trapped with `illegal cast` when `value` was a string.

Three faults combine; `instanto-teavm-core-patch` fixes each:

- `ClassInference` gave a returned variable the types of the result's array
  items, rather than giving those types to its items. It now handles a return as
  `writeValue` handles an argument.
- `ClassInference` ignored `nullCheck`, so a checked variable had none of its
  source's types. It now links the two, as it does for an assignment.
- `Inlining` ignored array types when collecting implementations, so the other
  types looked like the only ones. It now resolves an array's methods on
  `java.lang.Object`, as `Devirtualization` does.

[`ReturnedArrayDevirtualizationTeaVmTest`](../instanto-teavm-core-patch/src/test/java/io/instanto/teavm/ReturnedArrayDevirtualizationTeaVmTest.java)
reproduces it. Under Wasm GC the stock compiler fails to compile the test class;
with only the first two fixes, the array test traps. The draft report is
[inliner-devirtualizes-to-wrong-method.md](../teavm-issues/inliner-devirtualizes-to-wrong-method.md).

## Wasm GC fixes taken from TeaVM main

TeaVM 0.17.0's new Wasm GC code generator has faults that TeaVM's main branch
has since fixed but no release yet includes. With async support turned on they
stop real Sarto code from loading, so `instanto-teavm-core-patch` takes these
classes unchanged from main:

| Fault in 0.17.0 | Fixed on main by | Class |
| --- | --- | --- |
| A loop that waits on a monitor, with a handler for `InterruptedException`, gives a module the browser rejects: `br_on_cast must target a branch of arity at least 1`. Sarto's `ServiceScheduler` timer loop has this shape. | 9580cb42c, with e467cda68 and 5665364bd | `FlowReconstruction` |
| A conditional that suspends after an operand is already on the stack gives `not enough arguments on the stack for block`. | f4f1fef93, 213f0a9db, 7d182718c | `CoroutineTransformation` |
| An array built and filled across a stack change reads past its end: `ArrayIndexOutOfBoundsException` in sarto-persistence's IndexedDB entity manager. | 79a4a9541 | `WasmArrayConstructionOptimizer`, `WasmInstructionsOptimizer` |

[`SuspendingControlFlowTeaVmTest`](../instanto-teavm-core-patch/src/test/java/io/instanto/teavm/SuspendingControlFlowTeaVmTest.java)
covers the first two on JavaScript and Wasm GC; sarto-persistence's IndexedDB
tests cover the third. Remove these copies when a TeaVM release includes the
commits.

## Compiler fix proposals for review

The `upstream-fixes` directory holds the reproducers and draft source patches
written against TeaVM 0.16.0. Their state on 0.17.0:

| Defect | State in TeaVM 0.17.0 | Here |
| --- | --- | --- |
| Class initialization on exception paths | Fixed upstream ([#1289](https://github.com/konsoletyper/teavm/pull/1289)). | Patch removed; tests kept. |
| Cached field reads in catch handlers | Fixed upstream. | Not carried. |
| Global timer calls become null member calls | Still fails. | `instanto-teavm-jso-patch`. [timer.patch](../upstream-fixes/patches/timer.patch) |
| JSBody parameter name capture, including names the script reads as globals | Still fails. | Not carried; [minifier.patch](../upstream-fixes/patches/minifier.patch). |
| Invalid Wasm local after promise suspension | Fixed by the new Wasm GC code generator. | Not carried. |
| Callbacks in arrays and varargs are not converted | Still fails. | `instanto-teavm-jso-patch`. [functor-array.patch](../upstream-fixes/patches/functor-array.patch) |
| Private, static or package-private methods taken as overrides | Still fails. | `instanto-teavm-core-patch`. |
| A functor that came back from JavaScript cannot be passed as a functor | Fails in 0.16.0 and 0.17.0 under Wasm GC. | `instanto-teavm-jso-patch`. |
| A throwing catch handler escapes its enclosing try in JavaScript | New in this form; also fails on upstream main. | `instanto-teavm-core-patch`. |
| Inlining devirtualizes to the wrong method for a returned, null-checked value that can be an array | Fails in 0.17.0 and on main. | `instanto-teavm-core-patch`. |

TeaVM's author takes reports against the current main branch, not stable releases.
The review fixture still reads tag 0.16.0:

```sh
python3 upstream-fixes/verify.py --teavm-source ../teavm --level FULL
# Expected failures on the stock compiler:
python3 upstream-fixes/verify.py --teavm-source ../teavm --stock --level FULL
```

Use `--case class-init`, `field`, `timer`, `minifier` or `wasm` to apply and test
one proposal independently. The script applies patches in a temporary directory,
adapts source imports to Maven's relocated libraries, and places replacement
classes on the test compiler's classpath.

## Async support in TeaVM 0.17

TeaVM 0.17.0 compiles without coroutines unless asked, so `Thread.sleep`,
`Object.wait`, `JSPromise.await` and other `@Async` methods are a compile error
by default. Sarto's application and service POMs turn async on, because Sarto
services wait for calls by suspending. A TeaVM test that suspends needs
`@org.teavm.junit.AsyncEnabled` on its class or method; the annotation is
inherited, so a shared test base class can carry it.

## Opt in to ThreadLocal checks

Add the extension as a **project dependency** in the TeaVM application module:

```xml
<dependency>
  <groupId>io.instanto</groupId>
  <artifactId>instanto-teavm-extensions</artifactId>
  <scope>provided</scope>
</dependency>
```

The parent supplies its version. `provided` makes it visible to TeaVM's
application classpath without making it a transitive JVM runtime dependency.
JUnit 4.13.2 is a required dependency of this combined artifact so its JUnit
plugin can be loaded even during an ordinary application compilation. TeaVM
compiler dependencies are `provided`. Only reachable runtime code is emitted;
this does not bundle the compiler or all of JUnit into a browser application.

Then enable the check through the parent's compiler-property mapping:

```sh
mvn package -Dinstanto.teavm.threadLocalChecks=true
```

Both the dependency and the property are required. Without this parent, pass
`instanto.teavm.threadLocalChecks=true` in the TeaVM Maven plugin's `<properties>`
configuration. This is a TeaVM compiler property, not a browser runtime switch.
To disable the check, omit the property or set it to `false`, then rebuild.

When enabled, the plugin adds a check before TeaVM's standard `ThreadLocal.get`,
`set`, and `remove` implementations. It throws `UnsupportedOperationException`
when they run without Java execution context, before reading state, changing it,
or invoking `initialValue`. This includes uses inherited by
`ThreadLocal.withInitial` and third-party libraries. Subclasses that replace
these accessors without calling the standard implementation are outside its
coverage. The check does not instrument `Thread.currentThread`, repair thread
identity, propagate context, or make arbitrary native callbacks suspendable.

The same option also checks `AsyncCallback.complete` and `error`. One running
Java thread completing another thread's callback leaves the completing thread
with the wrong identity: `main` on Wasm GC, or the waiting thread on
JavaScript, where TeaVM then also refuses the call. That thread would then
read the wrong thread locals. TeaVM's own class library never does this. It
completes a callback either inside the `@Async` method while the caller
suspends, or later from the event loop. With checks on, completing from
another running Java thread throws `UnsupportedOperationException` before
anything changes. Complete the callback from a native callback, such as
`setTimeout`, instead.

In a raw browser callback, start independent Java work with
`new Thread(task).start()` before using thread locals. Completing TeaVM's
`AsyncCallback` resumes its associated continuation normally. Synchronous
callbacks nested inside an already running Java continuation retain that
continuation's context.

JavaScript checks the current coroutine when TeaVM includes its coroutine
runtime. For a wholly synchronous application, TeaVM has no such marker: the
plugin wraps the Java runner passed to `$rt_startThread` with a small marker,
restoring it in `finally` before native completion callbacks run. Wasm GC uses
the current fiber. Only JavaScript and Wasm GC are supported when checks are on;
requesting the check for another target fails the build. The JVM's ThreadLocal
implementation is never changed.

Valid accesses allocate nothing for the guard and perform no thread switch or
locking. Exact hot-path cost depends on generated code and the JavaScript/Wasm
engine; no percentage overhead is promised. With the option off there is no
guard code to execute.

## Tests

Run the extension's JVM tests and browser tests, including normal, optimized,
and minified JavaScript plus normal and optimized Wasm GC:

```sh
mvn -Pteavm-browser-tests -Dspotless.skip=true \
  -Dinstanto.teavm.threadLocalChecks=true clean verify
```

The profile requires Chrome/Chromium available to TeaVM's `browser-chrome`
runner. Individual test classes opt into checks with TeaVM's test annotation:

```java
@TeaVMProperties(@TeaVMProperty(
    key = "instanto.teavm.threadLocalChecks", value = "true"))
```

For tests in another project, add the same extension version with `test` scope.
TeaVMTestRunner discovers it on the test classpath. Enable checks for a whole
suite with `-Dinstanto.teavm.threadLocalChecks=true`: the extension uses this
compiler JVM system property when no TeaVM compiler property is supplied.
Explicit compiler properties (including `@TeaVMProperties`) take precedence,
so an explicit `false` remains a negative control in an enabled suite.
Maven's application compiler configuration is not automatically applied to the
test runner. Configuration tests and the Maven consumer below verify that
omitting both settings leaves the default behaviour intact.

Declare the extension **before `org.teavm:teavm-junit`** in the test module:

```xml
<!-- Must precede teavm-junit: shadows its entry point and runner. -->
<dependency>
  <groupId>io.instanto</groupId>
  <artifactId>instanto-teavm-extensions</artifactId>
  <scope>test</scope>
</dependency>
```

Do not append it to Surefire's additional classpath: TeaVM's original classes
would win. Replace an existing `teavm-rule-support` dependency with this one;
do not include both artifacts.

JUnit `TestRule` and `MethodRule` support is automatic for TeaVM test compilation.
It includes inherited rules, ordering and reflection metadata. Tests without
rules retain their normal lifecycle. This does not add `@ClassRule` support or
apply rules in TeaVMTestRunner's JVM execution path. See [JUnit support](junit-support.md).

TeaVM 0.17.0 runs an inherited or overridden `@Before` or `@After` method once
per test (upstream commit `4cb1b19`), so the copied `TeaVMTestRunner` is removed.
The rule-aware `TestEntryPoint` and its transformer are carried forward onto
0.17.0's runner, which also runs JUnit 5 tests: each test invocation, including
repeated and parameterised ones, runs inside the test case's rules.

The tests cover:

- rejecting `get`, `set` and `remove` in a callback, without running
  `initialValue`;
- preserving the waiting thread's state, independent Java threads, resumption,
  starting a Java thread from a callback, and synchronous access;
- rejecting a callback completed from another running Java thread, while
  completion from the event loop, inside the `@Async` method and through a
  monitor hand-over still works.

There is also a small real Maven consumer under
`instanto-teavm-extensions/src/it/consumer`. It has no Sarto dependency and no
coroutines. After installing this reactor, run its checks with Maven and Node:

```sh
./verify.sh
```

`verify.sh` first builds and installs all three modules with the compiler patch
and guard enabled for the browser suites, then invokes both consumer checks.
It needs Java 21, Maven,
Node and Chrome/Chromium. Extra Maven options are forwarded to both builds.
CI runs the reactor browser matrix with the flag enabled; the standalone
consumer comparison is currently a local check.

The consumer check compiles the application without the extension, with it present but
disabled, and with checks enabled. It requires byte-for-byte identical
JavaScript in the first two builds, and tests ordinary main execution, native
exports, completion callbacks, and marker cleanup after an exception.

## Class-library additions

`instanto-teavm-classlib` registers a TeaVM plugin, so adding it as a dependency
of a module TeaVM compiles is enough; `instanto-teavm-pom` manages its version.
It replaces no TeaVM class. It adds the missing methods to TeaVM's own
`String` and `Character` during compilation and delegates them to plain Java
helpers, and each addition steps aside when TeaVM already has the method.

It also corrects three `Character` methods TeaVM 0.16 and 0.17 get wrong, by replacing
their bodies with JDK-equivalent ones: `codePointCount(char[], int, int)` checks
only the slice's first character for surrogate pairs, the array form of
`offsetByCodePoints` ignores the slice's start, and the `CharSequence` form
accepts an invalid index when there is nothing to move. The corrections always
apply; the module's tests show when a TeaVM upgrade makes one redundant. Its
tests also check that `Throwable`'s suppressed exceptions work after every
constructor, which TeaVM 0.15 got wrong and 0.16 fixed.

`Character.getDirectionality` derives the bidirectional class from the
right-to-left script blocks and `Character.getType`, since TeaVM ships no bidi
table. Explicit separators and embedding controls take precedence over broad script
ranges, including U+060C, U+066A and U+FB29. This is still an approximation,
not a complete Unicode bidi table: marks within right-to-left blocks and other
weak or neutral characters may differ from the JDK. Use a proper Unicode bidi
data implementation when exact classification is required.

Two corrections come from the fixes linked from
[TeaVM #1341](https://github.com/konsoletyper/teavm/issues/1341), after the
[review](../teavm-issues/review-1341.md) of them. `Random.nextInt(bound)` uses the
JDK's specified algorithm, so a seed gives the JDK's sequence and a subclass's
`next(int)` is the bit source. `PriorityQueue` restores heap order in both
directions after removing an element, and its iterator returns elements that a
removal moves behind it. Both still fail on TeaVM 0.17.0 without them.

`ClasslibBackports` installs these by copying method templates into TeaVM's own
`Random` and `PriorityQueue` class models, and adds one private iterator class. It
replaces no whole class. The templates' fields describe TeaVM's existing layout;
if that layout or a signature changes in a TeaVM upgrade, compilation fails
instead of producing a wrong class. SpotBugs reports unwritten fields in the
templates because they are never instantiated; the browser tests exercise the
installed methods in their real classes.

A third fix from that review, for console byte writes and flushing, is in TeaVM
0.17.0. Its tests remain in `ConsoleWritesTest`.

## Releases

Publish `instanto-poms` first, then this repository, then consumers such as
`sarto-poms`.

`teavm-rule-support`, Cucumber Tea's `teavm-classlib-support` and
`teavm-compat`'s `teavm-classlib-compat` have been retired in favour of these
modules; [the migration guide](consumer-migration.md) lists the replacements.
The retired TeaVM 0.15 `Throwable` repair is reference source in
[legacy](../legacy/README.md), not a runtime dependency.
