/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.jso;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSClass;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.core.JSArray;
import org.teavm.jso.core.JSArrayReader;
import org.teavm.jso.core.JSNumber;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;

/**
 * Boxed numbers and booleans at the JavaScript boundary. On stock TeaVM 0.16.0 a {@code Double},
 * {@code Number} or {@code Boolean} reaches JavaScript as a Java object wherever it is passed:
 * constructor and method arguments, fields, arrays and values declared {@code Object}. A JavaScript
 * number read through a generic type, such as {@code JSArrayReader<Double>}, cannot be cast to
 * {@code Double}.
 */
@RunWith(TeaVMTestRunner.class)
@SkipJVM
public class BoxedValuesTest {
  @Before
  public void install() {
    installProbe();
  }

  @Test
  public void constructorArgumentsArriveAsPrimitives() {
    var probe = new BoxProbe(0.03, Integer.valueOf(7), Boolean.TRUE, 2.5, new Float[] {1.5f, null});
    assertEquals("number,number,boolean,number,object", argumentTypes(probe));
    assertEquals("number,null", elementTypes(probe, 4));
    var empty = new BoxProbe(null, null, null, null, null);
    assertEquals("object,object,object,object,object", argumentTypes(empty));
  }

  @Test
  public void fieldsAreStoredAsPrimitives() {
    var probe = new BoxProbe(null, null, null, null, null);
    probe.size = 0.5;
    probe.visible = true;
    assertEquals("number", propertyType(probe, "size"));
    assertEquals("boolean", propertyType(probe, "visible"));
    assertEquals(Double.valueOf(0.5), probe.size);
    assertEquals(Boolean.TRUE, probe.visible);
  }

  @Test
  public void methodArgumentsArriveAsPrimitives() {
    var target = target();
    target.take(0.25);
    assertEquals("number", lastType(target));
    target.takeNumber(Short.valueOf((short) 3));
    assertEquals("number", lastType(target));
    target.takeBoolean(false);
    assertEquals("boolean", lastType(target));
    target.takeObject(1.5);
    assertEquals("number", lastType(target));
    target.takeObject(Boolean.TRUE);
    assertEquals("boolean", lastType(target));
    target.takeAll(new Integer[] {1, 2});
    assertEquals("number,number", lastElementTypes(target));
    target.takeEach(1.5, 2);
    assertEquals("number,number", lastElementTypes(target));
    assertEquals("number", typeOf(4.5));
  }

  @Test
  public void resultsComeBackAsBoxes() {
    var target = target();
    assertEquals(Double.valueOf(0.5), target.ratio());
    assertEquals(Integer.valueOf(3), target.count());
    assertEquals(Double.valueOf(3), target.size());
    assertEquals(Boolean.TRUE, target.visible());
    assertNull(target.missing());
    assertArrayEquals(new Double[] {0.25, null, 2.0}, target.weights());
    Object any = target.any();
    assertTrue(any instanceof Double);
    assertEquals(1.5, (Double) any, 0);
  }

  @Test
  public void javaBoxesRoundTripThroughGenericJavaScript() {
    var doubles = new JSArray<Double>();
    doubles.push(1.5);
    assertEquals("number", arrayItemType(doubles));
    assertEquals(Double.valueOf(1.5), doubles.get(0));

    var flags = new JSArray<Boolean>();
    flags.push(true);
    assertEquals("boolean", arrayItemType(flags));
    assertTrue(flags.get(0));

    // GWT keeps Integer a Java object where Object is declared, so it round-trips unchanged.
    Integer seven = 7000;
    var integers = new JSArray<Integer>();
    integers.push(seven);
    assertSame(seven, integers.get(0));
  }

  @Test
  public void javaScriptPrimitivesReadThroughGenericTypesAreBoxes() {
    JSArrayReader<Double> numbers = numbers();
    Double first = numbers.get(0);
    assertEquals(Double.valueOf(1), first);
    Object second = numbers.get(1);
    assertTrue(second instanceof Double);
    assertTrue(second instanceof Number);
    JSArrayReader<Integer> integers = numbers();
    Integer one = integers.get(0);
    assertEquals(Integer.valueOf(1), one);
    JSArrayReader<Boolean> flags = flags();
    assertEquals(Boolean.FALSE, flags.get(0));
    Object flag = flags.get(0);
    assertTrue(flag instanceof Boolean);
  }

  @Test
  public void javaScriptTypesStillReadAsJavaScriptTypes() {
    JSArrayReader<JSNumber> numbers = numbers();
    assertEquals(2.5, numbers.get(1).doubleValue(), 0);
    Object held = numbers.get(1);
    assertTrue(held instanceof JSNumber);
    assertEquals(2.5, ((JSNumber) held).doubleValue(), 0);
  }

  @Test
  public void callbacksReceiveBoxes() {
    List<Object> received = new ArrayList<>();
    callWithNumber((Double value) -> received.add(value));
    callWithObject(value -> received.add(value instanceof Double ? value : "not a Double"));
    assertEquals(List.of(2.5, 2.5), received);
    assertEquals("number", callbackResultType(() -> 0.75));
  }

  @Test
  public void longsAndOtherNumbersStayJavaObjects() {
    var target = target();
    target.takeNumber(Long.valueOf(5));
    assertEquals("object", lastType(target));
    target.takeObject(Integer.valueOf(5));
    assertEquals("object", lastType(target));
    assertFalse(isNumber(Long.valueOf(5)));
  }

  @JSClass(name = "BoxProbe")
  public static class BoxProbe implements JSObject {
    public Double size;
    public Boolean visible;

    public BoxProbe(Double ratio, Number count, Boolean flag, Object any, Float[] values) {}
  }

  interface Target extends JSObject {
    void take(Double value);

    void takeNumber(Number value);

    void takeBoolean(Boolean value);

    void takeObject(Object value);

    void takeAll(Integer[] values);

    void takeEach(Number... values);

    Double ratio();

    Integer count();

    Number size();

    Boolean visible();

    Double missing();

    Double[] weights();

    Object any();
  }

  @JSFunctor
  interface NumberCallback extends JSObject {
    void accept(Double value);
  }

  @JSFunctor
  interface ObjectCallback extends JSObject {
    void accept(Object value);
  }

  @JSFunctor
  interface Supplier extends JSObject {
    Double get();
  }

  @JSBody(
      script = "globalThis.BoxProbe = function(a, b, c, d, e) { this.args = [a, b, c, d, e]; };")
  private static native void installProbe();

  @JSBody(
      params = "probe",
      script =
          "return probe.args.map(function(v) { return v === null ? 'object' : typeof v; }).join();")
  private static native String argumentTypes(BoxProbe probe);

  @JSBody(
      params = {"probe", "index"},
      script =
          "return probe.args[index].map(function(v) { return v === null ? 'null' : typeof v; })"
              + ".join();")
  private static native String elementTypes(BoxProbe probe, int index);

  @JSBody(
      params = {"target", "name"},
      script = "return typeof target[name];")
  private static native String propertyType(JSObject target, String name);

  @JSBody(
      script =
          "var last = function(v) { this.last = v; };"
              + "return { take: last, takeNumber: last, takeBoolean: last, takeObject: last,"
              + " takeAll: last,"
              + " takeEach: function() { this.last = Array.prototype.slice.call(arguments); },"
              + " ratio: function() { return 0.5; }, count: function() { return 3; },"
              + " size: function() { return 3; }, visible: function() { return true; },"
              + " missing: function() { return undefined; },"
              + " weights: function() { return [0.25, undefined, 2]; },"
              + " any: function() { return 1.5; } };")
  private static native Target target();

  @JSBody(params = "target", script = "return typeof target.last;")
  private static native String lastType(Target target);

  @JSBody(
      params = "target",
      script = "return target.last.map(function(v) { return typeof v; }).join();")
  private static native String lastElementTypes(Target target);

  @JSBody(params = "value", script = "return typeof value;")
  private static native String typeOf(Double value);

  @JSBody(params = "value", script = "return typeof value === 'number';")
  private static native boolean isNumber(Object value);

  @JSBody(params = "array", script = "return typeof array[0];")
  private static native String arrayItemType(JSArray<?> array);

  @JSBody(script = "return [1, 2.5];")
  private static native <T> JSArrayReader<T> numbers();

  @JSBody(script = "return [false];")
  private static native JSArrayReader<Boolean> flags();

  @JSBody(params = "callback", script = "callback(2.5);")
  private static native void callWithNumber(NumberCallback callback);

  @JSBody(params = "callback", script = "callback(2.5);")
  private static native void callWithObject(ObjectCallback callback);

  @JSBody(params = "supplier", script = "return typeof supplier();")
  private static native String callbackResultType(Supplier supplier);
}
