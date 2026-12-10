/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.TeaVMTestRunner;

/** {@code ConcurrentHashMap.newKeySet()} and its Java 8 view behave as a mutable set. */
@RunWith(TeaVMTestRunner.class)
public class ConcurrentHashMapKeySetTest {
  @Test
  public void newKeySetProvidesAMutableSet() {
    Set<String> values = ConcurrentHashMap.newKeySet();
    assertNotNull(values);
    assertTrue(values.isEmpty());

    assertTrue(values.add("alpha"));
    assertTrue(values.add("beta"));
    assertFalse(values.add("alpha"));
    assertEquals(2, values.size());
    assertTrue(values.contains("beta"));

    assertTrue(values.remove("alpha"));
    assertFalse(values.contains("alpha"));
    assertEquals(1, values.size());

    values.clear();
    assertTrue(values.isEmpty());
  }

  @Test
  public void newKeySetWithCapacityProvidesAMutableSet() {
    Set<Integer> values = ConcurrentHashMap.newKeySet(4);
    assertTrue(values.add(1));
    assertTrue(values.add(2));
    assertEquals(2, values.size());
  }
}
