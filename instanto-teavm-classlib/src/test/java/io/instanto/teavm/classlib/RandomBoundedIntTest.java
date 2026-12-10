/*
 * Copyright 2026 Carl Stainton
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import static org.junit.Assert.*;

import java.util.Random;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.TeaVMTestRunner;

/** Expected sequences are also checked against java.util.Random by the JVM leg. */
@RunWith(TeaVMTestRunner.class)
public class RandomBoundedIntTest {
  @Test
  public void seededSequencesMatchTheJdk() {
    assertSequence(62, 6, 41, 34, 54, 2, 59, 3, 32);
    assertSequence(1000, 130, 763, 248, 884, 970);
    assertSequence(64, 46, 3, 43, 3, 19);
  }

  private static void assertSequence(int bound, int... expected) {
    Random random = new Random(42);
    for (int value : expected) assertEquals(value, random.nextInt(bound));
  }

  @Test
  public void usesTheSubclassBitSourceAndRejectsBiasedCandidates() {
    ScriptedRandom random = new ScriptedRandom(Integer.MAX_VALUE, 7);
    assertEquals(7, random.nextInt((1 << 30) + 1));
    assertEquals(2, random.calls);
    assertEquals(31, random.bits);
  }

  @Test
  public void powerOfTwoUsesHighBits() {
    ScriptedRandom random = new ScriptedRandom(1 << 30);
    assertEquals(32, random.nextInt(64));
    assertEquals(31, random.bits);
    assertEquals(1, random.calls);
  }

  @Test
  public void boundOneStillConsumesOneValue() {
    ScriptedRandom random = new ScriptedRandom(Integer.MAX_VALUE);
    assertEquals(0, random.nextInt(1));
    assertEquals(1, random.calls);
    assertEquals(31, random.bits);
  }

  @Test
  public void largestBoundRejectsItsExcludedEndpoint() {
    ScriptedRandom random = new ScriptedRandom(Integer.MAX_VALUE, Integer.MAX_VALUE - 1);
    assertEquals(Integer.MAX_VALUE - 1, random.nextInt(Integer.MAX_VALUE));
    assertEquals(2, random.calls);
  }

  @Test
  public void invalidBoundsDoNotConsumeRandomness() {
    ScriptedRandom random = new ScriptedRandom(0);
    for (int bound : new int[] {0, -1, Integer.MIN_VALUE}) {
      try {
        random.nextInt(bound);
        fail("Expected IllegalArgumentException for " + bound);
      } catch (IllegalArgumentException expected) {
        assertEquals(0, random.calls);
      }
    }
  }

  private static final class ScriptedRandom extends Random {
    private final int[] values;
    int calls;
    int bits;

    ScriptedRandom(int... values) {
      this.values = values;
    }

    @Override
    protected int next(int requestedBits) {
      bits = requestedBits;
      // Fail rather than hang if a broken rejection loop consumes too many values.
      if (calls == values.length) throw new AssertionError("Random source exhausted");
      return values[calls++];
    }
  }
}
