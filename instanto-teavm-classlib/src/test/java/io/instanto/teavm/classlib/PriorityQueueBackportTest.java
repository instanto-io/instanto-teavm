/*
 * Copyright 2026 Carl Stainton
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.List;
import java.util.PriorityQueue;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.TeaVMTestRunner;

@RunWith(TeaVMTestRunner.class)
public class PriorityQueueBackportTest {
  @Test
  public void removingAnInteriorElementCanRequireSiftingUp() {
    PriorityQueue<Integer> queue = example();
    assertTrue(queue.remove(22));
    for (int expected : new int[] {1, 3, 9, 10, 16, 23}) {
      assertEquals(Integer.valueOf(expected), queue.poll());
    }
    assertNull(queue.poll());
  }

  @Test
  public void iteratorVisitsTheMovedElementExactlyOnceAndCanRemoveIt() {
    PriorityQueue<Integer> queue = example();
    List<Integer> visited = new ArrayList<>();
    Iterator<Integer> iterator = queue.iterator();
    while (iterator.hasNext()) {
      int value = iterator.next();
      assertFalse("duplicate " + value, visited.contains(value));
      visited.add(value);
      if (value == 22 || value == 9) iterator.remove();
    }
    visited.sort(null);
    assertEquals(Arrays.asList(1, 3, 9, 10, 16, 22, 23), visited);
    for (int expected : new int[] {1, 3, 10, 16, 23}) {
      assertEquals(Integer.valueOf(expected), queue.poll());
    }
    assertTrue(queue.isEmpty());
  }

  @Test
  public void mixedOperationsMatchAnIndependentListOracle() {
    checkOperations(Comparator.naturalOrder());
    checkOperations(Comparator.reverseOrder());
    checkOperations(Comparator.comparingInt(value -> value / 7));
  }

  private static void checkOperations(Comparator<Integer> comparator) {
    PriorityQueue<Integer> queue = new PriorityQueue<>(comparator);
    List<Integer> expected = new ArrayList<>();
    // Independent bit stream: this test must not depend on the Random backport.
    int state = 0x13579bdf;
    for (int i = 0; i < 5000; i++) {
      state ^= state << 13;
      state ^= state >>> 17;
      state ^= state << 5;
      int value = (state & Integer.MAX_VALUE) % 250;
      if (expected.isEmpty() || (state & 3) < 2) {
        queue.offer(value);
        expected.add(value);
      } else if ((state & 3) == 2) {
        assertEquals(expected.remove(Integer.valueOf(value)), queue.remove(value));
      } else {
        Integer minimum = expected.stream().min(comparator).get();
        Integer actual = queue.poll();
        assertEquals(0, comparator.compare(minimum, actual));
        assertTrue(expected.remove(actual));
      }
      assertEquals(expected.size(), queue.size());
    }
    while (!expected.isEmpty()) {
      Integer minimum = expected.stream().min(comparator).get();
      Integer actual = queue.poll();
      assertEquals(0, comparator.compare(minimum, actual));
      assertTrue(expected.remove(actual));
    }
    assertNull(queue.poll());
  }

  @Test
  public void iteratorEnforcesRemoveAndModificationContracts() {
    PriorityQueue<Integer> queue = example();
    Iterator<Integer> iterator = queue.iterator();
    try {
      iterator.remove();
      fail();
    } catch (IllegalStateException expected) {
    }
    iterator.next();
    iterator.remove();
    try {
      iterator.remove();
      fail();
    } catch (IllegalStateException expected) {
    }
    queue.offer(99);
    try {
      iterator.next();
      fail();
    } catch (ConcurrentModificationException expected) {
    }
  }

  private static PriorityQueue<Integer> example() {
    PriorityQueue<Integer> result = new PriorityQueue<>();
    for (int value : new int[] {16, 1, 10, 22, 23, 3, 9}) result.offer(value);
    return result;
  }
}
