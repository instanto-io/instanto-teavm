/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.teavm.jso.impl;

import java.lang.reflect.Array;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.core.JSArray;
import org.teavm.jso.core.JSArrayReader;
import org.teavm.jso.core.JSBoolean;
import org.teavm.jso.core.JSNumber;

/**
 * Boxed numbers and booleans at the JavaScript boundary.
 *
 * <p>A {@code Double} or {@code Boolean} reaches JavaScript as a plain number or boolean, and a
 * JavaScript number or boolean comes back as a {@code Double} or {@code Boolean}, as they do under
 * GWT. Where a box type is declared, every numeric box crosses as a number and comes back as the
 * declared box.
 *
 * <p>This class is runtime code with no static state. {@link JSBoxTypes} holds what the compiler
 * needs, and {@link JSClassProcessor} leaves casts and {@code instanceof} in this class alone, so
 * the checks below do not call back into it.
 */
public final class JSBoxes {
  private JSBoxes() {}

  /** A value declared {@code Object}: a Double or Boolean becomes a JavaScript primitive. */
  public static JSObject javaToJs(Object value) {
    if (value instanceof Double) {
      return JSNumber.valueOf(((Double) value).doubleValue());
    }
    if (value instanceof Boolean) {
      return JSBoolean.valueOf(((Boolean) value).booleanValue());
    }
    return JSWrapper.javaToJs(value);
  }

  /** A value declared as a box: any numeric box becomes a number, a Boolean a boolean. */
  public static JSObject boxToJs(Object value) {
    if (value == null) {
      return null;
    }
    if (value instanceof Double
        || value instanceof Float
        || value instanceof Integer
        || value instanceof Short
        || value instanceof Byte) {
      return JSNumber.valueOf(((Number) value).doubleValue());
    }
    if (value instanceof Boolean) {
      return JSBoolean.valueOf(((Boolean) value).booleanValue());
    }
    // A Long or another Number in a Number slot stays a Java object, as before.
    return JSWrapper.dependencyJavaToJs(value);
  }

  /** An array declared with a box element type, as a JavaScript array of primitives. */
  public static JSObject boxesToJs(Object[] array) {
    if (array == null) {
      return null;
    }
    var result = new JSArray<JSObject>(array.length);
    for (int i = 0; i < array.length; ++i) {
      result.set(i, boxToJs(array[i]));
    }
    return result;
  }

  /** A JavaScript value read where a box type is declared. Null and undefined become null. */
  public static Object jsToBox(Class<?> type, JSObject value) {
    if (value == null || isUndefined(value)) {
      return null;
    }
    if (isNumber(value)) {
      return number(type, asDouble(value));
    }
    if (isBoolean(value)) {
      return Boolean.valueOf(asBoolean(value));
    }
    // A Java object that crossed unchanged, such as a Long in a Number slot.
    return JSWrapper.jsToJava(value);
  }

  /** A JavaScript array read where an array of a box type is declared. */
  public static Object[] jsToBoxes(Class<?> type, JSObject array) {
    if (array == null || isUndefined(array)) {
      return null;
    }
    var items = (JSArrayReader<JSObject>) array;
    var result = (Object[]) Array.newInstance(type, items.getLength());
    for (int i = 0; i < result.length; ++i) {
      result[i] = jsToBox(type, items.get(i));
    }
    return result;
  }

  /**
   * Before a cast to a box type: a JavaScript number or boolean held as a Java object, for example
   * one read through a generic {@code JSPromise<Double>}, becomes the box.
   */
  public static Object castBox(Object value, Class<?> type) {
    if (!(value instanceof JSWrapper)) {
      return value;
    }
    var js = ((JSWrapper) value).js;
    if (isNumber(js) && type != Boolean.class) {
      return number(type, asDouble(js));
    }
    if (isBoolean(js) && type == Boolean.class) {
      return Boolean.valueOf(asBoolean(js));
    }
    return value;
  }

  /**
   * Before an {@code instanceof} test for Double, Number or Boolean: a JavaScript number is a
   * Double and a JavaScript boolean is a Boolean.
   */
  public static Object instanceBox(Object value) {
    if (!(value instanceof JSWrapper)) {
      return value;
    }
    var js = ((JSWrapper) value).js;
    if (isNumber(js)) {
      return Double.valueOf(asDouble(js));
    }
    if (isBoolean(js)) {
      return Boolean.valueOf(asBoolean(js));
    }
    return value;
  }

  /** As {@link #instanceBox}, for a value that is still a raw JavaScript value. */
  public static Object instanceBoxJs(JSObject value) {
    if (value == null || isUndefined(value)) {
      return null;
    }
    if (isNumber(value)) {
      return Double.valueOf(asDouble(value));
    }
    if (isBoolean(value)) {
      return Boolean.valueOf(asBoolean(value));
    }
    return JSWrapper.jsToJava(value);
  }

  private static Object number(Class<?> type, double value) {
    if (type == Float.class) {
      return Float.valueOf((float) value);
    }
    if (type == Integer.class) {
      return Integer.valueOf((int) value);
    }
    if (type == Short.class) {
      return Short.valueOf((short) value);
    }
    if (type == Byte.class) {
      return Byte.valueOf((byte) value);
    }
    return Double.valueOf(value);
  }

  @JSBody(params = "value", script = "return typeof value === 'number';")
  private static native boolean isNumber(JSObject value);

  @JSBody(params = "value", script = "return typeof value === 'boolean';")
  private static native boolean isBoolean(JSObject value);

  @JSBody(params = "value", script = "return typeof value === 'undefined';")
  private static native boolean isUndefined(JSObject value);

  @JSBody(params = "value", script = "return value;")
  private static native double asDouble(JSObject value);

  @JSBody(params = "value", script = "return value;")
  private static native boolean asBoolean(JSObject value);
}
