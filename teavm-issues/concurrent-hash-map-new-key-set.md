# `ConcurrentHashMap.newKeySet()` and its `KeySetView` are missing

## Reproducer

```java
Set<String> values = ConcurrentHashMap.newKeySet();
values.add("alpha");
```

TeaVM 0.17.0 reports:

```text
Method java.util.concurrent.ConcurrentHashMap.newKeySet()Ljava/util/concurrent/ConcurrentHashMap$KeySetView; was not found
```

The class-library transformer can add methods to TeaVM's existing
`TConcurrentHashMap`, but this API is not a single method:

- `newKeySet()` returns the nested `ConcurrentHashMap.KeySetView` type, which
  TeaVM does not implement.
- If the compiler falls back to the JDK class, the JDK `KeySetView.add` calls
  `ConcurrentHashMap.putVal`, and its iterator and spliterator use internal
  fields such as `table` and `sumCount`. TeaVM's Harmony-derived map uses
  `elementData` and has no `putVal`.

So adding only `newKeySet()` through `ClasslibAdditions` still compiles the JDK
`KeySetView` body and fails on those internal methods.

## Proposed upstream fix

Add a `TConcurrentHashMap.KeySetView` implementation and the static factories to
TeaVM's class library, or port the corresponding Harmony/OpenJDK surface. The
view can be a small `Set` backed by the existing map, as long as it is the type
named by the descriptor. Keep the public method descriptors identical to the JDK:

```java
static <K> ConcurrentHashMap.KeySetView<K, Boolean> newKeySet()
static <K> ConcurrentHashMap.KeySetView<K, Boolean> newKeySet(int initialCapacity)
```

Add compiler tests for `newKeySet()`, `newKeySet(4)`, `add`, `remove`,
`contains`, iteration and `clear`.

## Workaround

Use the portable idiom, available here as
`io.instanto.teavm.classlib.ConcurrentMaps.newKeySet()`:

```java
Set<String> values = ConcurrentMaps.newKeySet();
```

or directly:

```java
Set<String> values = Collections.newSetFromMap(new ConcurrentHashMap<>());
```

The semantics used by Sarto are the same: a mutable, thread-safe set backed by
`ConcurrentHashMap`, with weakly consistent iteration. It does not provide the
missing `KeySetView` type to code that names it explicitly.

## Status

Not reported upstream yet. TeaVM's class library is a deliberately partial,
Harmony-derived subset; concurrency support follows its green-thread model.
This is a coverage gap rather than a statement that the operation is unsafe.
