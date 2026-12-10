/*
 * Copyright 2026 Carl Stainton
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import static org.junit.Assert.assertEquals;

import java.nio.charset.StandardCharsets;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.classlib.impl.console.JsConsolePrintStream;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;

@RunWith(TeaVMTestRunner.class)
@SkipJVM
public class ConsoleWritesTest {
  @Test
  public void flushIsIdempotentAndAllowsSubsequentWrites() {
    Capture stream = new Capture();
    stream.flush();
    stream.write('a');
    stream.flush();
    stream.flush();
    stream.write('b');
    stream.flush();
    assertEquals("ab", stream.text.toString());
  }

  @Test
  public void arrayWritesAdvanceAcrossInternalChunks() {
    Capture stream = new Capture();
    String expected = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    byte[] bytes = ("prefix" + expected + "suffix").getBytes(StandardCharsets.UTF_8);
    stream.write(bytes, 6, expected.length());
    stream.flush();
    assertEquals(expected, stream.text.toString());
  }

  @Test
  public void splitUtf8AndMalformedFinalBytesSurviveRepeatedFlushes() {
    Capture stream = new Capture();
    byte[] euro = "€".getBytes(StandardCharsets.UTF_8);
    stream.write(euro, 0, 1);
    stream.write(euro, 1, 2);
    stream.flush();
    stream.write(0xe2);
    stream.flush();
    stream.write(euro, 0, euro.length);
    stream.flush();
    assertEquals("€\ufffd€", stream.text.toString());
  }

  private static final class Capture extends JsConsolePrintStream {
    final StringBuilder text = new StringBuilder();

    @Override
    public void print(String value) {
      text.append(value);
    }
  }
}
