/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.TeaVMTestRunner;

/**
 * An exception thrown by a catch handler is caught by an enclosing try. Optimised JavaScript
 * writes nested try statements as one try, which must not leave a throwing handler unprotected.
 */
@RunWith(TeaVMTestRunner.class)
public class NestedTryTeaVmTest {
  @Test
  public void handlerThatReturnsAfterThrowing() {
    assertEquals(500, returnsFromEachBranch());
  }

  @Test
  public void handlerThatContinuesAfterThrowing() {
    assertEquals(2, countsEachHandler());
  }

  @Test
  public void handlerThatOnlyAssignsStaysSimple() {
    assertEquals(400, assignsInHandler());
  }

  private static void fail() {
    Integer.parseInt("invalid input");
  }

  private static int returnsFromEachBranch() {
    try {
      try {
        fail();
        return 200;
      } catch (NumberFormatException inner) {
        fail();
        return 400;
      }
    } catch (Exception outer) {
      return 500;
    }
  }

  private static int count;

  private static int countsEachHandler() {
    count = 0;
    try {
      try {
        fail();
        count += 10;
      } catch (NumberFormatException inner) {
        count++;
        fail();
        count += 100;
      }
    } catch (Exception outer) {
      count++;
    }
    return count;
  }

  private static int assignsInHandler() {
    int result;
    try {
      try {
        fail();
        result = 200;
      } catch (NumberFormatException inner) {
        result = 400;
      }
    } catch (Exception outer) {
      result = 500;
    }
    return result;
  }
}
