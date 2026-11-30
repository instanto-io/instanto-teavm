/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm;

import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.TeaVMTestRunner;

/**
 * A method that null-checks its {@code Object} parameter, calls {@code toString()} on it and may
 * return it, where some caller passes an array. The inliner's class inference gave the returned
 * variable the result's array item types ({@code Colour}) and the null-checked variable no types
 * of its own, so the call became a direct call to {@code Enum.toString()}; under Wasm GC the class
 * no longer compiled. It also left array types out when choosing an implementation, so with those
 * fixed the call became {@code String.toString()} and the array trapped with "illegal cast".
 */
@RunWith(TeaVMTestRunner.class)
public class ReturnedArrayDevirtualizationTeaVmTest {
  enum Colour {
    RED
  }

  // Results are checked without passing them to JUnit's Object parameters, and converted values
  // are a class of their own, so nothing else adds array item types to convert's result.
  @Test
  public void stringPassedThroughAMethodThatAlsoReturnsArrays() {
    Object converted = convert("12", 1);
    assertTrue(converted instanceof Text && ((Text) converted).value.equals("12"));
    Object unchanged = convert("12", 0);
    assertTrue(unchanged instanceof String && ((String) unchanged).length() == 2);
  }

  @Test
  public void arrayPassedThroughTheSameMethod() {
    Colour[] colours = {Colour.RED};
    assertTrue(convert(colours, 0) == colours);
    // Makes Enum.toString() part of the program, so the inliner can choose it.
    assertTrue(colours[0].toString().equals("RED"));
  }

  private static Object convert(Object value, int mode) {
    String text = value.toString();
    if (mode == 1) {
      return new Text(text);
    }
    if (mode == 2) {
      return new Text(text.trim());
    }
    if (mode == 3) {
      return new Text(text.toUpperCase());
    }
    if (mode == 4) {
      return new Text(text.toLowerCase());
    }
    return value;
  }

  static final class Text {
    final String value;

    Text(String value) {
      this.value = value;
    }
  }
}
