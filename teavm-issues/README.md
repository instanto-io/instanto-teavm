# TeaVM issues

Faults in TeaVM that this repository works around or fixes, with their state
upstream. A draft here has a Java reproducer, where the fault lies and a proposed
fix, ready to file at https://github.com/konsoletyper/teavm/issues. Checked
against TeaVM 0.17.0 and master `2d924d9` (2026-11-27). TeaVM's author takes
reports against master, not against a stable release.

When an issue is filed, add its number here. When a TeaVM release includes a
fix, move it to the last table and remove our workaround once the release is
adopted.

## Not yet addressed upstream

| Fault | Where we fix it | Upstream | Draft |
| --- | --- | --- | --- |
| `@JSTopLevel` calls, such as `Window.setTimeout`, become calls on `null` in optimised JavaScript | `instanto-teavm-jso-patch` | Not reported | [jstoplevel-null-receiver.md](jstoplevel-null-receiver.md) |
| Java callbacks in arrays and varargs reach JavaScript as objects, not functions, and back | `instanto-teavm-jso-patch` | Not reported; related to [#504](https://github.com/konsoletyper/teavm/issues/504) | [functor-arrays-not-converted.md](functor-arrays-not-converted.md) |
| Virtual calls select subclass methods that do not override across package boundaries | `instanto-teavm-core-patch` | Not reported | [virtual-dispatch-across-packages.md](virtual-dispatch-across-packages.md) |
| In optimised JavaScript, an exception thrown by a catch handler escapes the enclosing try | `instanto-teavm-core-patch` | Not reported | [nested-try-handler-escapes.md](nested-try-handler-escapes.md) |
| The inliner's devirtualization calls the wrong method for a value that a method both null-checks and returns, when it can be an array (Wasm GC: compile failure or `illegal cast`) | `instanto-teavm-core-patch` | Not reported | [inliner-devirtualizes-to-wrong-method.md](inliner-devirtualizes-to-wrong-method.md) |
| Under Wasm GC, a functor that went to JavaScript and came back cannot be passed as a functor | `instanto-teavm-jso-patch` | Not reported; not yet checked on master | [functor-round-trip.md](functor-round-trip.md) |
| `String.format` has no `%e`, `%E`, `%g` or `%G` conversions | `instanto-teavm-classlib` | Support is deliberately partial; [#472](https://github.com/konsoletyper/teavm/issues/472) invites contributions. Patch not yet offered | [formatter-scientific-conversions.md](formatter-scientific-conversions.md) |
| `BigDecimal.round(MathContext)` returns some values unrounded | Not fixed; `ScientificFormats` rounds with `setScale` | Not reported | [bigdecimal-round-skips-rounding.md](bigdecimal-round-skips-rounding.md) |
| `UUID.randomUUID()` throws on pages that are not secure contexts, instead of using its fallback | `instanto-teavm-classlib` | Not reported | [random-uuid-insecure-context.md](random-uuid-insecure-context.md) |
| `String.lines()` is missing | `instanto-teavm-classlib` | Not reported | [string-lines-missing.md](string-lines-missing.md) |
| `Collection.parallelStream()` and `java.io.CharConversionException` are missing; stock `jakarta.servlet.http.HttpServlet` reaches both | `instanto-teavm-classlib` (`parallelStream` added by the transformer; `TCharConversionException` ported from Apache Harmony) | Not reported | [servlet-api-classlib-gaps.md](servlet-api-classlib-gaps.md) |
| `ConcurrentHashMap.newKeySet()` and its `KeySetView` are missing | `instanto-teavm-classlib` (fresh `T` view plus static factories) | Not reported | [concurrent-hash-map-new-key-set.md](concurrent-hash-map-new-key-set.md) |
| `codePointCount` and `offsetByCodePoints` give wrong answers for array slices and unchecked indices | `instanto-teavm-classlib` | Not reported; related to [#1327](https://github.com/konsoletyper/teavm/issues/1327) | [character-code-point-slices.md](character-code-point-slices.md) |
| `offsetByCodePoints` mishandles an unpaired low surrogate at the lower bound | `instanto-teavm-classlib` | [#1327](https://github.com/konsoletyper/teavm/issues/1327), open | Filed |
| `ConcurrentHashMap.computeIfAbsent` and `computeIfPresent` keep a mapping when the function returns null | `instanto-teavm-classlib` | [#1328](https://github.com/konsoletyper/teavm/issues/1328), open | Filed |
| `Character.getDirectionality` is missing | `instanto-teavm-classlib`, an approximation | Requested in [#1098](https://github.com/konsoletyper/teavm/issues/1098), open | None: a feature request exists |
| Seeded `Random.nextInt(bound)` gives a different sequence from the JDK and ignores a subclass's `next(int)` | `instanto-teavm-classlib`, a backport | [#1325](https://github.com/konsoletyper/teavm/issues/1325); fix in the fork linked from [#1341](https://github.com/konsoletyper/teavm/issues/1341) | [review-1341.md](review-1341.md) |
| `PriorityQueue` removal can leave the heap out of order, and its iterator can skip an element a removal moves | `instanto-teavm-classlib`, a backport | Fix in the fork linked from [#1341](https://github.com/konsoletyper/teavm/issues/1341) | [review-1341.md](review-1341.md) |
| A DOM node from another window fails a cast to its DOM type, because the check uses the current window's constructor | `DomRealmPlugin` in [webapp-testkit-dom](https://github.com/instanto-io/webapp-testkit) | Not reported | [cross-window-dom-casts.md](cross-window-dom-casts.md) |
| JUnit `@Rule` fields and methods are ignored in compiled tests | `instanto-teavm-extensions` | [PR #1253](https://github.com/konsoletyper/teavm/pull/1253) declined in that form; the maintainer suggested a class transformer | None |

## Fixed only as proposals

Tested patches under [`upstream-fixes`](../upstream-fixes), not packaged for
consumers.

| Fault | Upstream | Patch |
| --- | --- | --- |
| The minifier lets a generated JSBody parameter name capture an identifier in the script | Not reported | [minifier.patch](../upstream-fixes/patches/minifier.patch) |

## Fixed on TeaVM main, not yet released

Copied unchanged from main into `instanto-teavm-core-patch`; remove the copies
when a release includes them.

| Fault in 0.17.0 | Upstream |
| --- | --- |
| A loop waiting on a monitor with an `InterruptedException` handler gives an invalid Wasm GC module | 9580cb42c, e467cda68, 5665364bd (`FlowReconstruction`) |
| A conditional that suspends after an operand is on the stack gives an invalid Wasm GC module | #1380, #1393, 7d182718c (`CoroutineTransformation`) |
| Wasm GC array construction folded across a stack change reads past the array's end | 79a4a9541 |

## Fixed in TeaVM 0.17.0

Our workarounds for these are removed; their tests stay as regressions.

| Fault | Upstream |
| --- | --- |
| Class initialisation removed from exception handlers | [PR #1289](https://github.com/konsoletyper/teavm/pull/1289) |
| Inherited or overridden `@Before` and `@After` run more than once | [PR #1262](https://github.com/konsoletyper/teavm/pull/1262), merged by hand as [4cb1b19](https://github.com/konsoletyper/teavm/commit/4cb1b19bff29770e2df6ced960c293dc3db1a1a5) |
| An optimised field read in a catch handler returns a value from the skipped try path | [#1329](https://github.com/konsoletyper/teavm/issues/1329) |
| An invalid Wasm GC local after a promise suspends | Fixed by the new Wasm GC code generator |
| Console byte writes repeat chunks, throw on flush or leave the decoder unusable | [#1335](https://github.com/konsoletyper/teavm/issues/1335); `ConsoleWritesTest` keeps checking it |

## Not TeaVM faults

| Behaviour | Upstream | Here |
| --- | --- | --- |
| A JavaScript callback can see the `ThreadLocal` values of a thread that is suspended | [#1271](https://github.com/konsoletyper/teavm/issues/1271): expected, thread state is undefined in native callbacks | Opt-in ThreadLocal checks in `instanto-teavm-extensions` report such access |
| `Throwable`'s suppressed exceptions were null after some constructors in 0.15 | Fixed in 0.16 by [PR #1252](https://github.com/konsoletyper/teavm/pull/1252) | Retired; reference source in [`legacy`](../legacy/README.md) |
