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

## Implemented fix here

`instanto-teavm-classlib` supplies a fresh TeaVM class-library type named
`org.teavm.classlib.java.util.concurrent.TConcurrentHashMap$KeySetView` and
adds the two static factories to `ConcurrentHashMap`. The view is written
against TeaVM's map API; it does not reuse the JDK implementation. The
transformer also preserves the `newKeySet(int)` capacity hint.

The portable fallback remains available as
`io.instanto.teavm.classlib.ConcurrentMaps.newKeySet()`:

```java
Set<String> values = ConcurrentMaps.newKeySet();
```

or directly:

```java
Set<String> values = Collections.newSetFromMap(new ConcurrentHashMap<>());
```

Both forms provide the same mutable, thread-safe set semantics. The exact
`ConcurrentHashMap.newKeySet()` API is now available to code compiled with this
classlib addition.

## Status

Not reported upstream yet. TeaVM's class library is a deliberately partial,
Harmony-derived subset; concurrency support follows its green-thread model.
This is a coverage gap rather than a statement that the operation is unsafe.
