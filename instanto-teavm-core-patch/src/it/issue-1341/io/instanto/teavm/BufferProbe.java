/*
 * Copyright 2026 Carl Stainton
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm;

import static org.junit.Assert.*;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ReadOnlyBufferException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.EachTestCompiledSeparately;
import org.teavm.junit.TeaVMTestRunner;

@RunWith(TeaVMTestRunner.class)
@EachTestCompiledSeparately
public class BufferProbe {
  @Test
  public void duplicatePreservesBackingOriginAtNonzeroPosition() {
    for (ByteBuffer buffer : new ByteBuffer[] {ByteBuffer.allocate(12), ByteBuffer.allocateDirect(12)}) {
      for (int i = 0; i < 12; i++) buffer.put(i, (byte) (10 + i));
      buffer.position(3);
      ByteBuffer slice = buffer.slice();
      slice.position(2);
      for (ByteBuffer copy : new ByteBuffer[] {slice.duplicate(), slice.asReadOnlyBuffer()}) {
        if (!copy.isReadOnly() && slice.hasArray()) {
          assertEquals(slice.arrayOffset(), copy.arrayOffset());
        }
        assertEquals(2, copy.position());
        assertEquals(13, copy.get(0));
        assertEquals(15, copy.get());
      }
    }
  }

  @Test
  public void readOnlyByteBufferDoesNotExposeItsArray() {
    ByteBuffer buffer = ByteBuffer.wrap(new byte[4]).asReadOnlyBuffer();
    assertFalse(buffer.hasArray());
    try {
      buffer.array();
      fail();
    } catch (ReadOnlyBufferException expected) { }
    try {
      buffer.arrayOffset();
      fail();
    } catch (ReadOnlyBufferException expected) { }
  }

  @Test
  public void readOnlyTypedBufferDoesNotExposeItsArray() {
    IntBuffer buffer = IntBuffer.wrap(new int[4]).asReadOnlyBuffer();
    assertFalse(buffer.hasArray());
    try {
      buffer.array();
      fail();
    } catch (ReadOnlyBufferException expected) { }
    try {
      buffer.arrayOffset();
      fail();
    } catch (ReadOnlyBufferException expected) { }
  }

  @Test
  public void typedViewCopyUsesTheSourceOffset() {
    // Native order selects the typed-array copy path on JavaScript, rather than DataView.
    IntBuffer source = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asIntBuffer();
    for (int i = 0; i < source.capacity(); i++) source.put(i, 100 + i);
    source.position(2).limit(5);
    IntBuffer destination = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asIntBuffer();
    destination.position(1);
    destination.put(source.asReadOnlyBuffer());
    assertEquals(102, destination.get(1));
    assertEquals(103, destination.get(2));
    assertEquals(104, destination.get(3));
    assertEquals(4, destination.position());
  }

  @Test
  public void copyingFromAReadOnlyByteViewDoesNotWriteToTheSource() {
    IntBuffer source = ByteBuffer.allocateDirect(32).asIntBuffer();
    for (int i = 0; i < source.capacity(); i++) source.put(i, 100 + i);
    source.position(2).limit(5);
    IntBuffer destination = IntBuffer.wrap(new int[8]);
    destination.position(1);
    destination.put(source.asReadOnlyBuffer());
    assertEquals(102, destination.get(1));
    assertEquals(103, destination.get(2));
    assertEquals(104, destination.get(3));
    assertEquals(2, source.position());
    assertEquals(102, source.get(2));
  }
}
