/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;

import java.io.CharConversionException;
import java.io.IOException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.TeaVMTestRunner;

/**
 * {@code java.io.CharConversionException} exists under TeaVM and is an {@code IOException}; on the
 * JVM it is the JDK's own.
 */
@RunWith(TeaVMTestRunner.class)
public class CharConversionExceptionTest {

  @Test
  public void carriesItsMessage() {
    assertEquals(
        "Not an ISO 8859-1 character: ł",
        new CharConversionException("Not an ISO 8859-1 character: ł").getMessage());
  }

  @Test
  public void hasNoMessageByDefault() {
    assertNull(new CharConversionException().getMessage());
  }

  @Test
  public void isCaughtAsAnIoException() {
    CharConversionException thrown = new CharConversionException("bad");
    try {
      throwIo(thrown);
      fail("not thrown");
    } catch (IOException caught) {
      assertSame(thrown, caught);
    }
  }

  @Test
  public void hasTheJdkName() {
    assertEquals(
        "java.io.CharConversionException", new CharConversionException().getClass().getName());
  }

  private static void throwIo(IOException exception) throws IOException {
    throw exception;
  }
}
