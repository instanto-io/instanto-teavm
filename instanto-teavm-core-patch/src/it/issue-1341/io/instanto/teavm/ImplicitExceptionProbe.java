/*
 * Copyright 2026 Carl Stainton
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.EachTestCompiledSeparately;
import org.teavm.junit.TeaVMTestRunner;

/** Integration probes for #1341's dependency-analysis and null-check type-flow changes. */
@RunWith(TeaVMTestRunner.class)
@EachTestCompiledSeparately
public class ImplicitExceptionProbe {
  private static int index = 4;
  private static boolean throwCustom;
  private static int sink;

  @Test
  public void implicitArrayExceptionRetainsItsClassName() {
    int[] array = new int[4];
    String result = "not thrown";
    try {
      sink = array[index];
    } catch (RuntimeException failure) {
      result = failure.getClass().getName();
    }
    assertEquals("java.lang.ArrayIndexOutOfBoundsException", result);
  }

  @Test
  public void handlerDoesNotDispatchImplicitExceptionToCustomSubclass() {
    int[] array = new int[4];
    int offset = index;
    CustomException custom = throwCustom ? new CustomException() : null;
    String result = "not thrown";
    try {
      if (custom != null) throw custom;
      sink = array[offset];
    } catch (RuntimeException failure) {
      result = "custom".equals(failure.getMessage()) ? "custom" : "other";
    }
    assertEquals("other", result);
  }

  @Test
  public void thrownValueRetainsSubclassThroughNullCheck() {
    int[] array = new int[4];
    CustomException custom = new CustomException();
    String result = "not thrown";
    try {
      sink = array[index - 4];
      if (sink == 0) throw custom;
    } catch (RuntimeException failure) {
      result = failure.getMessage();
    }
    assertEquals("custom", result);
  }

  private static final class CustomException extends RuntimeException {
    @Override
    public String getMessage() {
      return "custom";
    }
  }
}
