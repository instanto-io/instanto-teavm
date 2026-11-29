# Under Wasm GC, a functor that came back from JavaScript cannot be passed as a functor

**TeaVM:** 0.16.0 and 0.17.0, Wasm GC. JavaScript output is correct. Not yet
checked on master.

## Reproducer

```java
@JSFunctor
public interface Fn extends JSObject {
    JSObject call(JSObject value);
}

public interface Target extends JSObject {
    JSObject apply(Fn fn, JSObject value);
}

@Test
public void functorThatCameBackFromJavaScript() {
    Fn fn = value -> JSString.valueOf("seen " + ((JSString) value).stringValue());
    Fn kept = (Fn) keep(fn);
    assertEquals("seen x", ((JSString) target().apply(kept, JSString.valueOf("x"))).stringValue());
}

@JSBody(params = "value", script = "return value;")
private static native JSObject keep(JSObject value);

@JSBody(script = "return { apply: function(f, v) { return f(v); } };")
private static native Target target();
```

**Expected:** passes. **Actual (Wasm GC):** `TypeError: Cannot read properties of
undefined (reading 'call')`.

## Where the fault lies

JavaScript receives TeaVM's wrapper around the Java lambda, an object with a
`call` method. The cast `(Fn) keep(fn)` calls `JS.functionAsObject`, which assumes
its argument is a JavaScript function and wraps it in a new object whose `call`
invokes it. Passing that object as a functor then calls `JS.function`, whose
Wasm GC runtime (`asFunction`) only accepts TeaVM's wrapper around a Java object.

## Proposed fix

Convert to a functor object only when the value is a JavaScript function, and
pass any other object on unchanged. When converting a functor to a function, pass
a JavaScript function on unchanged. `instanto-teavm-jso-patch` does this in
`JSFunctors`; `FunctorRoundTripTest` covers it.
