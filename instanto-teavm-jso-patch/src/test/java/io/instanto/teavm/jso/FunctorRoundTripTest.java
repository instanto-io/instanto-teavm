/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.jso;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.core.JSString;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;

/**
 * A Java functor handed to JavaScript as a plain object comes back as a JavaScript function, and
 * can be passed on where the functor is declared. Under Wasm GC, stock TeaVM fails with "Cannot
 * read properties of undefined (reading 'call')".
 */
@RunWith(TeaVMTestRunner.class)
@SkipJVM
public class FunctorRoundTripTest {
  @JSFunctor
  public interface Fn extends JSObject {
    JSObject call(JSObject value);
  }

  public interface Target extends JSObject {
    JSObject apply(Fn fn, JSObject value);

    JSObject applyAll(Fn[] fns, JSObject value);
  }

  @Test
  public void functorThatCameBackFromJavaScript() {
    Fn fn = FunctorRoundTripTest::seen;
    Fn kept = (Fn) keep(fn);
    assertEquals("seen x", text(target().apply(kept, JSString.valueOf("x"))));
  }

  @Test
  public void functorPassedDirectly() {
    assertEquals("seen x", text(target().apply(FunctorRoundTripTest::seen, JSString.valueOf("x"))));
  }

  @Test
  public void arrayOfFunctorsThatCameBackFromJavaScript() {
    Fn fn = FunctorRoundTripTest::seen;
    Fn kept = (Fn) keep(fn);
    assertEquals("seen x", text(target().applyAll(new Fn[] {kept}, JSString.valueOf("x"))));
  }

  private static JSObject seen(JSObject value) {
    return JSString.valueOf("seen " + text(value));
  }

  private static String text(JSObject value) {
    return ((JSString) value).stringValue();
  }

  @JSBody(params = "value", script = "return value;")
  private static native JSObject keep(JSObject value);

  @JSBody(
      script =
          "return { apply: function(f, v) { return f(v); },"
              + " applyAll: function(fs, v) { return fs[0](v); } };")
  private static native Target target();
}
