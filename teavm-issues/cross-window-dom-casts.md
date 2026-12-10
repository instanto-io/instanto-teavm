# A DOM node from another window fails a cast to its DOM type

**TeaVM version:** 0.17.0. JavaScript and Wasm GC backends.

## Summary

A Java cast or `instanceof` against a JSO DOM type, such as
`HTMLInputElement`, is checked with JavaScript's `instanceof` against the
constructor of the window the program runs in. Each window has its own DOM
constructors, so an element created in an iframe fails the check: the cast
throws `ClassCastException` for an element that is an `HTMLInputElement`.

JavaScript's own `instanceof` behaves the same way across windows, so upstream
may consider this expected. It matters to tests and applications that work with
the document of a same-origin iframe.

## Reproducer

```java
@RunWith(TeaVMTestRunner.class)
@SkipJVM
public class FrameTest {
  @Test
  public void childElementRetainsItsTypeThroughObject() {
    HTMLIFrameElement frame = (HTMLIFrameElement) HTMLDocument.current().createElement("iframe");
    HTMLDocument.current().getBody().appendChild(frame);
    try {
      Object value = frame.getContentDocument().createElement("input");
      assertTrue(value instanceof HTMLInputElement);
      HTMLInputElement input = (HTMLInputElement) value;
      input.setValue("ok");
      assertEquals("ok", input.getValue());
      assertFalse(value instanceof HTMLButtonElement);
    } finally {
      frame.getParentNode().removeChild(frame);
    }
  }
}
```

The first assertion fails, with optimisation on or off.

## Where it happens

`JS.instanceOf` and `JS.instanceOfOrNull` make the check. In JavaScript,
`JSNativeInjector` writes them as `obj instanceof cls`, where `cls` is the
constructor in the current window. Under Wasm GC they are imports from the
`teavmJso` module that do the same.

## Our workaround

`DomRealmPlugin` in webapp-testkit-dom replaces both methods, in JavaScript and
Wasm GC. It tries the ordinary check first, then accepts a DOM node through the
constructor of the same name in the node's own window
(`node.ownerDocument.defaultView`). A node of the wrong element type still fails,
and other JavaScript objects keep the ordinary check. webapp-testkit-dom's
`DomRealmTeaVmTest` covers it.
