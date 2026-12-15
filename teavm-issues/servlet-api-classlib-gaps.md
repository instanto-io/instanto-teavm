# `Collection.parallelStream()` and `CharConversionException` are missing

## Reproducer

Any servlet compiled by TeaVM that extends stock `jakarta.servlet.http.HttpServlet`
(jakarta.servlet-api 6.1.0). Its inherited `doTrace` reaches both:

- `HttpServlet.isSensitiveHeader` searches a `List` of header names with
  `parallelStream().anyMatch(...)`;
- `ServletOutputStream.print(String)` throws `java.io.CharConversionException`
  for a character outside ISO 8859-1.

Smaller reproducers:

```java
List.of("a", "b").parallelStream().anyMatch("b"::equals);
throw new java.io.CharConversionException("bad");
```

TeaVM 0.17.0 reports that `java.util.Collection.parallelStream()` was not found
and that the class `java.io.CharConversionException` was not found.

## Cause

`TCollection` has `stream()` and `spliterator()` but not `parallelStream()`, and
the class library has no `TCharConversionException`. TeaVM's master has neither
(checked 2026-12-15).

## Proposed upstream fix

- Add `default TStream<E> parallelStream()` to `TCollection` with the JDK's body,
  `TStreamSupport.stream(spliterator(), true)`. TeaVM's `TStreamSupport` already
  ignores the parallel flag, so the stream is sequential, which the JDK permits.
- Add `TCharConversionException extends TIOException`, ported from Apache
  Harmony's `java.io.CharConversionException` like TeaVM's other `java.io`
  exceptions.

## Implemented fix here

`instanto-teavm-classlib`:

- `ClasslibAdditions` adds `parallelStream()` to `java.util.Collection` as a
  default method calling `CollectionAdditions.parallelStream(this)`, and steps
  aside if TeaVM provides it.
- `org.teavm.classlib.java.io.TCharConversionException` is the Harmony class,
  under its Apache licence header. Unlike a method addition, a whole class cannot
  step aside: if TeaVM adds its own, remove this one when that release is adopted.

Tests: `CollectionParallelStreamTest`, `CharConversionExceptionTest`.
