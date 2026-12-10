/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.TeaVMTestRunner;

/** The portable replacement for the missing {@code ConcurrentHashMap.newKeySet()}. */
@RunWith(TeaVMTestRunner.class)
public class ConcurrentHashMapKeySetHelperTest {
  @Test
  public void helperProvidesAMutableSet() {
    Set<String> values = ConcurrentMaps.newKeySet();
    assertTrue(values.add("alpha"));
    assertFalse(values.add("alpha"));
    assertTrue(values.add("beta"));
    assertEquals(2, values.size());
    assertTrue(values.remove("alpha"));
    assertFalse(values.contains("alpha"));
    values.clear();
    assertTrue(values.isEmpty());
  }

  @Test
  public void helperAcceptsAnInitialCapacity() {
    Set<Integer> values = ConcurrentMaps.newKeySet(4);
    assertTrue(values.add(1));
    assertTrue(values.add(2));
    assertEquals(2, values.size());
  }
}
