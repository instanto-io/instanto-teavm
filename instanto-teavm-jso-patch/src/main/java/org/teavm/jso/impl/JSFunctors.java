/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.teavm.jso.impl;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/**
 * Converts a value passed where a {@code @JSFunctor} is declared into a JavaScript function.
 *
 * <p>A Java object implementing the functor becomes a function, as TeaVM converts it. A value that
 * is already a JavaScript function is passed on unchanged. A functor that went to JavaScript and
 * came back is converted from its Java object again: under Wasm GC TeaVM's own conversion is given
 * the bare Java object and fails with "Cannot read properties of undefined (reading 'call')".
 */
public final class JSFunctors {
  private JSFunctors() {}

  /** {@code value} as a JavaScript function calling its method {@code method}. */
  public static JSObject function(JSObject value, JSObject method) {
    if (value == null || isFunction(value)) {
      return value;
    }
    // Under Wasm GC a JavaScript wrapper that came back from JavaScript is unwrapped to the Java
    // object it wraps, although its declared type is a JavaScript one. The conversion needs the
    // wrapper, which the object's own marshallToJs gives again.
    Object javaValue = value;
    if (javaValue instanceof JSMarshallable marshallable) {
      return JS.function(marshallable.marshallToJs(), method);
    }
    return JS.function(value, method);
  }

  /**
   * {@code value} as an object whose method {@code method} calls it. A JavaScript function is
   * converted as TeaVM converts it; anything else, such as TeaVM's own wrapper around a Java functor
   * that went to JavaScript and came back, already is such an object and is passed on unchanged.
   */
  public static JSObject object(JSObject value, JSObject method) {
    if (value == null || !isFunction(value)) {
      return value;
    }
    return JS.functionAsObject(value, method);
  }

  @JSBody(params = "value", script = "return typeof value === 'function';")
  private static native boolean isFunction(JSObject value);
}
