/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.AsyncEnabled;
import org.teavm.junit.TeaVMTestRunner;

/**
 * A method that can suspend saves and restores its locals. Under Wasm GC a local that holds a value
 * known never to be null, such as a string constant checked against an interface, must still be
 * saved when the method suspends before the local is set.
 */
@RunWith(TeaVMTestRunner.class)
@AsyncEnabled
public class SuspendingMethodLocalsTeaVmTest {
  @Test
  public void constantCheckedAfterSuspending() throws InterruptedException {
    Thread.sleep(1);
    assertEquals("other", kind("value"));
  }

  @Test
  public void constantCheckedBeforeSuspending() throws InterruptedException {
    var first = kind("value");
    Thread.sleep(1);
    assertEquals("other", first);
  }

  @Test
  public void constantCheckedOnEitherSideOfSuspending() throws InterruptedException {
    var builder = new StringBuilder();
    for (var i = 0; i < 2; ++i) {
      builder.append(kind("value")).append(';');
      Thread.sleep(1);
    }
    assertEquals("other;other;", builder.toString());
  }

  private static String kind(Object value) {
    if (value instanceof Runnable) {
      ((Runnable) value).run();
      return "runnable";
    }
    return "other";
  }
}
