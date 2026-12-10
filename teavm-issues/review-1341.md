# Review of the fixes linked from TeaVM #1341

**Update, 2026-12-10:** this repository now builds on TeaVM 0.17.0. On 0.17.0
the `Random.nextInt(bound)` and `PriorityQueue` tests still fail without our
backports, so both remain. The console byte-write fault is fixed in 0.17.0, so
that backport is removed; its tests remain as `ConsoleWritesTest`. The review
below is as written against 0.16.0.

Reviewed 2026-11-13 against Instanto TeaVM `27aed61`, whose packaged compiler
baseline is TeaVM 0.16.0. Existing uncommitted minifier work was excluded.
Source: [TeaVM #1341](https://github.com/konsoletyper/teavm/issues/1341).
This is a review and adoption assessment, not an approval of the fork as a whole.
The initial assessment imported no production fixes. The follow-up below adopts
three focused classlib backports after integration checks. Browser checks used
unminified output throughout.

## Recommendation

The console byte-write correction, `Random.nextInt(int bound)`, and priority-queue
removal/iteration are now integrated through our classlib plugin. Buffer corrections
are next: probes reproduce five failures, but the full seven-element-type
and storage-backend matrix remains necessary before adoption.

Review the exception/SSA/inference changes as a coordinated compiler workstream.
They address distinct defects and have dependencies on each other; our existing
class-initialization fix does not cover the group. Keep our access-aware virtual
method resolver when adapting any changes to inference or inlining.

Do not import the floating-point conversion changes unchanged. Their own
evaluation reports correct-to-incorrect cases, not just unresolved pre-existing
failures. Defer the larger async initialization, missing-type, math and file-I/O
changes until their integration assumptions have been tested on 0.16.0.

## Adoption follow-up, 2026-11-13

`ClasslibBackports` installs selected Java method templates into TeaVM's existing
models. It checks private field layouts and replacement method descriptors;
new methods are explicitly listed. `Random.nextInt(bound)` is a new override of
the inherited `RandomGenerator` default in 0.16.0. The queue retains the original
`removeAt(int):void` signature, adds private repair helpers and a private iterator,
and limits sift-down to internal nodes to avoid child-index overflow. The original
constructors and unrelated methods remain in use.

The classlib `verify` build passes all **40 tests**, including **13 new regression
methods**, with Java 21, unminified JS and WasmGC (normal and optimized).
Random/queue tests also run on the JVM; the TeaVM-specific console class cannot
be instantiated on the JVM and its three tests use `@SkipJVM`.
Disabling only the new transformer gives **9 failures out of 13**: four random,
two queue and all three console tests. Re-enabling it passes all 13. The normal
SpotBugs high-priority gate passes. Template unwritten-field warnings remain
because those fields are supplied by TeaVM's original classes.
The normal core `clean verify` also passes all **45 tests**, including the
package-boundary dispatch and overlay binary-compatibility checks. The opt-in
probes below do not enter that normal suite.

The next integration probes are retained under
[`src/it/issue-1341`](../instanto-teavm-core-patch/src/it/issue-1341).
They use our existing compiler overlay and stock 0.16.0 classlib, compile each
method separately to avoid hiding reachability bugs, and are enabled explicitly:

```sh
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home \
  mvn -B -pl instanto-teavm-core-patch \
  -Pteavm-browser-tests,issue-1341-review -Dteavm.junit.minified=false \
  -Dspotless.skip=true -Dtest=ImplicitExceptionProbe,BufferProbe test
```

**This is an expected-failing diagnostic suite**, not part of normal verification.
The retained probes have seven failures among eight methods (reported as errors by
the browser runner):

| Probe | Observed failure or guard |
| --- | --- |
| Implicit array exception class name | JavaScript returns `null` instead of `java.lang.ArrayIndexOutOfBoundsException` |
| Caught implicit exception beside a custom exception | Optimized JS calls the custom subclass's `getMessage()` on the wrong exception |
| Read-only byte and int buffers | `hasArray()` incorrectly returns true in JS |
| Copy read-only byte-backed int view into an array-backed int buffer | WasmGC destination remains zero instead of receiving 102, 103, 104 |
| Duplicate of a slice at nonzero position | JS reports backing-array offset 5 instead of 3 |
| Native-order typed-view copy | JS copies from the destination index: first value is 101 instead of 102 |
| Explicit custom throw through a null check | Passes; retained as a guard |

Next, integrate implicit exception types in **both** dependency analysis and
class inference, with the null-check assignment edge. Test array receiver
normalization in our `VirtualMethodResolver` path before adding initializer-error
inference. Keep SSA/dominator changes separate until handler/loop/shared-phi tests
and the duplicate-incoming growth check exist. For buffers, public read-only
access and internal copy access must change together; test all element types,
overlapping slices, storage combinations and source immutability. No compiler or
buffer implementation from these groups is packaged yet.

## Our fixes outside #1341 and current upstream status

All current fixes remain in place for the TeaVM 0.16.0 baseline. Upstream merge
status alone is insufficient to retire them: first adopt a released version
containing the fix and pass the affected backend regressions with our workaround
disabled. Keep the regression tests after removing a redundant workaround.

Checked upstream master
[`22d48051`](https://github.com/konsoletyper/teavm/commit/22d480516054a8663dbade744992645bfa9f47a1)
and issue search on 2026-11-13. Source inspection still finds the fault mechanisms
for our `@JSTopLevel` null receiver, callback arrays/varargs, package-boundary
virtual dispatch, and Unicode array-slice/index corrections. These are not listed
in #1341. No matching report was found for those four broader fixes; callback
conversion relates to #504 and the Unicode work includes the separately reported
low-surrogate issue [#1327](https://github.com/konsoletyper/teavm/issues/1327), still open.

Other differences from the earlier inventory:

- `String.lines()` is outside #1341 but now implemented upstream by
  [PR #1345](https://github.com/konsoletyper/teavm/pull/1345), merged 7 November.
- Our proposal-only catch-handler field-read fix, outside #1341's explicit list,
  is now upstream in [f4e90ab6](https://github.com/konsoletyper/teavm/commit/f4e90ab6ab7d252c70cad10fe94346b3e9d4accc)
  (6 November, closes #1329). It is no longer an outstanding submission proposal;
  its unbundled patch and regression fixture remain for the 0.16.0 baseline.
- Our null-compute map fix **is** listed in #1341; upstream now addresses it in
  [7883fc41](https://github.com/konsoletyper/teavm/commit/7883fc417b19d848feb6b1a06eee753de56a4449)
  (13 November, closes #1328). The new upstream `computeIfPresent` also caches
  its computed value across retries; retain our helper until the async-interleaving
  concern below is resolved.
- JUnit `@Rule` support and our approximate directionality implementation are
  outside #1341 and are already known upstream via declined PR #1253 and open
  feature request #1098. Lifecycle handling is already merged upstream.
- The Wasm promise-local and JSBody minifier proposals are also outside the list;
  searches found no matching reports. They remain proposals, and minifier work
  was excluded from this adoption.

## Findings that affect adoption

### 1. The floating-point conversion proposal has acknowledged regressions

[PR 13](https://github.com/ethanresnick/teavm/pull/13), merged as
[`d63a78443`](https://github.com/ethanresnick/teavm/commit/d63a78443e16c18ffd9a5a69253f5dbfb9e362ff),
reports subnormal values changing from correct to incorrect: 86 double
formatting cases, 68 float formatting cases and 43 float parsing cases in its
reported sample. These are author-reported measurements, not independently
reproduced here. Existing table-precision limitations explain the mechanism but
do not make the newly incorrect results acceptable automatically.

The bit-level changes are substantial: subnormal normalization, rounding
intervals, tie handling and parser midpoint recognition. The performance
follow-up, [PR 75](https://github.com/ethanresnick/teavm/pull/75), claims identical
output to that implementation; it therefore does not remove this blocker.
Require a retained corpus of newly failing inputs and an explicit correctness
decision before adoption. Do not describe #735 as resolved.

### 2. Whole-file compiler replacement would lose our existing dispatch fix

The fork's array correction is small and conceptually sound: arrays participate
in virtual-call resolution through `java.lang.Object`. However, the fork's
`Inlining` context still uses generic `resolveImplementation`, whereas our
`Inlining` and `ClassInference` use `VirtualMethodResolver` to preserve Java
access and package-boundary rules. Importing those complete fork files would
discard that behavior. Apply the array-type normalization to our resolver path,
and retain the package-boundary regression suite.

The dependency relationship matters too: the fork says its null-check type-flow
correction exposed the array problem. Our basic array reproducers currently pass,
so passing those tests cannot establish that this backport is effective. A new
test must fail for the intended dispatch error before claiming verification.

### 3. Several final commits are broader than their titles or PR descriptions

The final random commit changes `RandomGenerator` defaults and
`ThreadLocalRandom` as well as `Random`. The final map commit implements retained
table chains with forwarding entries, rather than the snapshot iterator
described in its PR body. The ZIP commit also changes concatenated GZIP members,
stream skipping and short reads. The math commit changes JavaScript expression
rendering and multiple transcendental functions, not just `log10`.

These are reasons to review pinned final source and extract coherent fixes, not
to reject them merely for being large. Separate compatibility additions,
correctness repairs and performance changes so each has an understandable test
and maintenance cost.

### 4. The compiler fixes have real dependency and packaging constraints

- The SSA handler-version fix includes duplicate-incoming removal in
  `NullnessInformation`. Keep the two together: the commit describes repeated
  analysis otherwise multiplying phi inputs. Its nested-loop deduplication is
  quadratic in the incoming count; measure large shared-handler cases before
  adopting it in a widely used compiler.
- The split-graph `DominatorWalker` changes traversal for multiple clients,
  including nullness analysis and write barriers, not just class initialization.
  Check all clients and nested/loop/shared handlers. Its context still exposes
  the original CFG/dominator tree; document the distinction from the new walk
  tree for future callbacks.
- The implicit-exception change must update both dependency analysis and class
  inference, including propagation across null checks. The initializer-error
  follow-up depends on the new helper and on initializer dependency handling
  already present in the fork.
- The missing-type change removes the old three-argument
  `PreciseTypeInference` constructor. A partial class overlay retaining old
  callers would have a binary-linkage problem. Our overlay compatibility test
  deliberately checks retained signatures; preserve a compatibility overload or
  update and validate the complete caller set.
- The fork source uses unshaded HPPC names in places where the published 0.16.0
  artifact uses `org.teavm.hppc`. Source-level applicability is not sufficient
  evidence of compatibility with our Maven overlay.

### 5. Keep the existing narrow ConcurrentHashMap fix

Our `ConcurrentMaps` helpers already address the two null-compute-result cases
from #1328. The fork adds useful but separate behavior: null rejection,
`KeySetView`, traversal during mutation, entry semantics and hash spreading.
There is no reason to replace our two helpers solely to address that issue.

The fork's claim about matching JDK bucket iteration order is not a Java API
requirement. Tests should assert map contents and weak consistency rather than
require an incidental JDK iteration sequence. Its forwarding-chain iterator
design also deserves resize/removal/reinsertion and retained-memory tests.
See the [Java 21 map contract](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/ConcurrentHashMap.html).

There is an additional source-level concern before any wholesale replacement:
the fork's `computeIfPresent` retains `newValueComputed` across retries after the
observed value changes. Our helper recomputes after a failed conditional update.
Exercise an async remapping function with an intervening update before treating
the two implementations as equivalent. This is a review concern about a
cooperative-thread interleaving, not a reproduced failure in this review.

## Cross-reference and disposition

“Absent” in the existing-coverage column describes the initial assessment, before
the three adoptions above. It means absent from packaged modules and proposal
patches, not proof that every reproducer fails on our baseline. “Source review”
does not mean the fork's reported tests were rerun here.

| Fix / pinned source | Existing coverage | Correctness and quality assessment | Disposition |
| --- | --- | --- | --- |
| [Handler SSA versions, `588a94dd0`](https://github.com/ethanresnick/teavm/commit/588a94dd0) | Absent | Treating parameters as definitions and retaining versions at throw points addresses the right invariant. Keep nullness deduplication; review its worst-case cost. | Coordinated compiler backport; not yet verified locally. |
| [Exception-path facts, `982f3cecd`](https://github.com/ethanresnick/teavm/commit/982f3cecd) | Related `ClassInitElimination` fix packaged; field-read fix is proposal-only | Split entry/completion dominance is appropriate. This changes a shared walker; it neither replaces our elimination fix nor packages the field-read proposal. | Valuable, but test every walker client and SSA interactions. |
| [Implicit exception types, `c77fde80d`](https://github.com/ethanresnick/teavm/commit/c77fde80d), #1324 / fork PR 98 | Absent | Centralizing implicit types avoids analysis drift. Conservative propagation is sensible. Both analyses and the null-check assignment edge are necessary. | Review with array and initializer inference fixes. |
| [Initializer-error inference, `0484ac6f7`](https://github.com/ethanresnick/teavm/commit/0484ac6f7) | Absent; separate from our class-init elimination | Accounts for backend-generated initializer errors and caches per-class results. Assumes dependency information is complete for cache lifetime. | Import only with its helper/dependency prerequisites. |
| [Array receivers, `08c3c053e`](https://github.com/ethanresnick/teavm/commit/08c3c053e) | Our patched inference/inlining still skip arrays | Small shared normalization helper is clear; preserve our resolver. Ordinary local reproducers passed, so reproduction is incomplete. | Good candidate after a discriminating compiler test. |
| [Phi-only uses, `8bf2e0eb3`](https://github.com/ethanresnick/teavm/commit/8bf2e0eb3) | Absent | A phi of another variable does not merge the original variable's redefinitions. The narrow condition matches that distinction. | Candidate; require IR regression and C coroutine checks. |
| [Escape-analysis phis, `c3335e8f5`](https://github.com/ethanresnick/teavm/commit/c3335e8f5), #1248 / fork PR 101 | Absent | Joining field sets across copies/phis is more complete than the initial reverse-edge proposal. Keeping unreplaceable phis avoids dangling uses. | Candidate; verify aliases, null inputs, disjoint fields and allocation elimination. |
| [Async initializer lock, `f48a646e3`](https://github.com/ethanresnick/teavm/commit/f48a646e3) | Absent | Distinguishes owner recursion from other threads and restores interruption. Global parallel arrays and generated state machines rely on cooperative execution and careful suspension boundaries. | Defer to dedicated runtime review with races, failures and interrupted waiters. |
| [Reflective async initialization, `b1d8988ea`](https://github.com/ethanresnick/teavm/commit/b1d8988ea) | Absent | Delegating initialization to the static callee can supply a real suspension point. Depends on insertion for every applicable static callee. Other reflection paths remain known gaps. | Separate integration review; not a complete reflection initialization fix. |
| [Buffer views/copies, `e02b6e84d`](https://github.com/ethanresnick/teavm/commit/e02b6e84d) | Absent | A duplicate retains position and backing offset; adding position twice is wrong. Internal backing-array access preserves copying from read-only sources while public access is restricted. Non-byte copy direction/source-index corrections also look justified. | Strong candidate; test all element types, overlapping views, direct/read-only sources and both backends. |
| [PriorityQueue, `2b2de342b`](https://github.com/ethanresnick/teavm/commit/2b2de342b) | Absent | Down-then-up repair restores the heap. The iterator's moved-up queue is necessary to avoid missing or repeating elements; a sift-only cherry-pick is incomplete. Independent model tests passed. | Adopted as a complete removal/iterator change; 4 packaged regression tests pass. |
| [ZIP/reset, `6ce999654`](https://github.com/ethanresnick/teavm/commit/6ce999654) | Absent | Resetting stale inflater/deflater input and separating compressed input from skip output are sound invariants. GZIP concatenation adds substantially more state and EOF behavior. | Split reset/skip/short-read repairs from GZIP changes; test each on 0.16. |
| [Wait handler cleanup, `e8cf07fb6`](https://github.com/ethanresnick/teavm/commit/e8cf07fb6) | Absent | Identity-guarded clearing avoids removing a replacement handler. The surrounding fork code already has other wait-lifecycle changes; its GC test is timing-sensitive. | Small candidate after checking prerequisites; add deterministic lifecycle assertions. |
| [Fiber growth, fork PR 23](https://github.com/ethanresnick/teavm/pull/23), #1258; `b8068a09c` | Absent from packaged extensions | Copying only live stack entries without suspendable library calls is sensible. The same commit also guards a missing Wasm array-function supertype. Its PR explicitly requires the earlier async fix associated with upstream #1308. | Do not cherry-pick the loop alone. |
| [Integer division, fork PR 114](https://github.com/ethanresnick/teavm/pull/114), #1249; `a70ea7818` | Absent | Checks precede inlining; unused divisions must retain throwing behavior. MIN/-1 handling is distinct from strict-mode zero checks. Final diff also covers unsigned operations and C runtime support. | Separate strict/non-strict and all-backend integration tests required. |
| [Missing types, fork PR 129](https://github.com/ethanresnick/teavm/pull/129), #1218; `61b9ed737` | Absent | Distinguishing truly missing classes from merely unlinked classes is essential. Bottom-type mapping affects signatures, merges, catch generation, arraycopy and binary encoding. | Defer whole change; preserve constructor compatibility and validate actual Wasm modules. |
| [Console byte writes, fork PR 12](https://github.com/ethanresnick/teavm/pull/12), #1335; `a830720cb` | Absent | Saving the action before clearing it, advancing source offset and resetting the decoder are clear, focused corrections. Tests target all three defects. | Adopted; split UTF-8, repeated/empty flush and chunk-offset checks pass. |
| [ConcurrentHashMap, fork PR 39](https://github.com/ethanresnick/teavm/pull/39), #1328; `2f87947fb` | Null-compute cases already packaged and tested | Much broader final implementation than our fix; API additions and iterator redesign need their own review. | Retain ours; evaluate additional gaps separately. |
| [Random, fork PR 54](https://github.com/ethanresnick/teavm/pull/54), #1325; `c6993e5cc` | Absent | `nextInt(bound)` uses the specified 31-bit source and rejection rule. Power-of-two shift is equivalent to scaling for positive bounds. Broader generator defaults are a separate compatibility choice. | Bounded-int override adopted; 6 packaged regression tests pass. Broader defaults deferred. |
| [Math, fork PR 126](https://github.com/ethanresnick/teavm/pull/126), #1319; `d3df8411d` | Absent; current minifier proposal addresses different naming faults | Preserving expression grouping is correct even with unminified output. The numerical ports require that grouping, accurate constants and backend-specific validation; the PR also depends on earlier StrictMath work. | Split renderer correctness from numerical algorithms; no blanket approval. |
| [RandomAccessFile, fork PR 143](https://github.com/ethanresnick/teavm/pull/143), #606; `72f32fe89` | Absent | `writable && !readable` isolates the in-memory truncation repair. Full commit also changes closing, resizing, native update streams and durability, with custom-accessor behavior changes. | Extract the truncation correction; dedicated review for lifecycle/sync changes. |
| [Floating conversion, fork PRs 13 and 75](https://github.com/ethanresnick/teavm/pull/13), #735; `d63a78443`, `16bdbea4e` | Absent | Partial improvement with acknowledged newly incorrect subnormal results; performance work does not repair remaining accuracy gaps. | Do not adopt unchanged. |

## Independent evidence from this review

### Bounded random values

Six new regression methods were temporarily run in our classlib module with
Java 21, JS and Wasm GC enabled, optimized variants enabled and minification
disabled. Four methods failed on the current implementation. The seeded example
returned 53 rather than 6 for `new Random(42).nextInt(62)` on both JS and Wasm GC.
The tests also check subclass `next(bits)` use, rejection, power-of-two bounds,
bound one, the largest bound and invalid bounds.

Separately, the proposed bounded-int method was extracted into a JVM subclass
of `Random`, expanding only the bound-validation helper. Across 128 seeds,
14 bounds and 1,000 draws per combination, all **1,792,000 results** matched
JDK 21. A subsequent `nextLong()` also matched after every combination, checking
that the algorithm consumed the same random state. This verifies the isolated
algorithm, not a TeaVM transformer or the broader PR's generator defaults.
The [Java 21 Random specification](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/Random.html)
pins this method's algorithm and subclass bit-source behavior.

### Priority queue

The final fork queue source was compiled on Java 21 with TeaVM collection type
names mapped to their JDK counterparts, the class renamed and the natural-order
comparator mapped to `Comparator.naturalOrder()`. Heap and iterator logic were
unchanged. A separate list model checked **150,000 mixed operations**, including
offer, poll, object removal, iterator removal, removeIf, duplicates and tied
comparators. Every step checked contents and draining a copied queue in order;
iterator-removal walks checked every occurrence was visited exactly once.

The stock 0.16.0 source was adapted in the same way as a negative control:
inserting `16, 1, 10, 22, 23, 3, 9` then removing `22` drained as
`[1, 3, 10, 9, 16, 23]`. The candidate drained as `[1, 3, 9, 10, 16, 23]`.
This supports the algorithm but does not replace compiled JS/Wasm tests.
The [queue contract](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/PriorityQueue.html)
requires heap-head ordering; iterator ordering itself is unspecified.

### Array dispatch

Three local scenarios were run through the core module's JVM/browser runner.
The reference-array and primitive-array cases passed. The nested-array case
failed on Wasm GC with a string such as `null@2b10cd1f` rather than the expected
array class name. That is not evidence of the proposed dispatch failure and
must not be counted as a successful reproduction of it. No candidate compiler
patch was installed for this run.

### Limits and artifacts

This review inspected the listed commit diffs and test approaches. It did not
rerun the entire fork suite, benchmark the compiler changes, test C/Windows, or
prove the larger numeric/async algorithms. Broader items above remain integration
assessments rather than correctness sign-offs. PR-reported results are identified
as such and are not included in the independent test counts.

After the initial review, temporary regression tests were removed from active
Maven test sources. The adopted Random regression is now retained in the classlib
suite; known-failing integration probes are kept behind the explicit profile above.
Local evidence is retained under `target/issue-1341-review/`: Java reproducers,
the adapted algorithm harness, and `random-before.log` / `array-before.log`.
This directory is ignored by Git and is removed by a root clean.

The browser command was:

```sh
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home \
  mvn -B -pl MODULE -Pteavm-browser-tests -Dteavm.junit.minified=false \
  -Dspotless.skip=true -Dtest=TEST test
```

Use `instanto-teavm-classlib` / `RandomBoundedIntTest` for the retained passing
regression. The historical `ArrayReceiverTeaVmTest` can be restored from local
evidence to the core module for further investigation; its limitation is described
above. The maintained integration probes use the separate command in the follow-up.
