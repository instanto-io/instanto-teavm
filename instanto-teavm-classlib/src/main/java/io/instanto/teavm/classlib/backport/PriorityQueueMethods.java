/*
 * Copyright 2014 Alexey Andreev
 * Copyright 2026 Ethan Resnick, Carl Stainton
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib.backport;

import java.util.Arrays;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.NoSuchElementException;

/** Selected method templates, adapted from ethanresnick/teavm 2b2de342b. */
public abstract class PriorityQueueMethods<E> {
  // These fields describe the existing TeaVM layout; they are never installed or instantiated here.
  private Object[] data;
  private Comparator<Object> comparator;
  private int size;
  private int version;

  private void ensureCapacity(int capacity) {
    throw new AssertionError("Template stub: TeaVM supplies ensureCapacity");
  }

  public boolean offer(E value) {
    if (value == null) throw new NullPointerException();
    ensureCapacity(size + 1);
    instantoSiftUp(size, value);
    size++;
    version++;
    return true;
  }

  // Preserve the original descriptor for poll/remove and any untouched callers.
  private void removeAt(int index) {
    instantoRemoveAt(index);
  }

  private Object instantoRemoveAt(int index) {
    version++;
    int last = --size;
    Object item = data[last];
    data[last] = null;
    if (index == last) return null;
    if (instantoSiftDown(index, item) == index && instantoSiftUp(index, item) != index) {
      return item;
    }
    return null;
  }

  private int instantoSiftUp(int index, Object item) {
    while (index > 0) {
      int parent = (index - 1) / 2;
      if (comparator.compare(item, data[parent]) >= 0) break;
      data[index] = data[parent];
      index = parent;
    }
    data[index] = item;
    return index;
  }

  private int instantoSiftDown(int index, Object item) {
    // Only internal nodes have children; this also keeps index * 2 + 1 from overflowing.
    int half = size >>> 1;
    while (index < half) {
      int next = index * 2 + 1;
      int right = next + 1;
      if (right < size && comparator.compare(data[right], data[next]) < 0) next = right;
      if (comparator.compare(item, data[next]) <= 0) break;
      data[index] = data[next];
      index = next;
    }
    data[index] = item;
    return index;
  }

  public Iterator<E> iterator() {
    return new InstantoIterator();
  }

  private final class InstantoIterator implements Iterator<E> {
    private static final int MOVED_UP = -2;
    private int index;
    private int knownVersion = version;
    private int removeIndex = -1;
    private Object removeElement;
    private Object[] movedUp;
    private int movedUpCount;
    private int movedUpIndex;

    @Override
    public boolean hasNext() {
      checkVersion();
      return index < size || movedUpIndex < movedUpCount;
    }

    @Override
    @SuppressWarnings("unchecked")
    public E next() {
      checkVersion();
      if (index < size) {
        removeIndex = index;
        return (E) data[index++];
      }
      if (movedUpIndex < movedUpCount) {
        removeIndex = MOVED_UP;
        removeElement = movedUp[movedUpIndex];
        movedUp[movedUpIndex++] = null;
        return (E) removeElement;
      }
      throw new NoSuchElementException();
    }

    @Override
    public void remove() {
      checkVersion();
      if (removeIndex >= 0) {
        Object moved = instantoRemoveAt(removeIndex);
        if (moved == null) {
          index = removeIndex;
        } else {
          // The replacement moved behind the cursor. Return it after the array scan.
          if (movedUp == null) movedUp = new Object[4];
          else if (movedUpCount == movedUp.length)
            movedUp = Arrays.copyOf(movedUp, movedUpCount * 2);
          movedUp[movedUpCount++] = moved;
        }
      } else if (removeIndex == MOVED_UP) {
        for (int i = 0; i < size; i++) {
          if (data[i] == removeElement) {
            instantoRemoveAt(i);
            break;
          }
        }
        removeElement = null;
      } else {
        throw new IllegalStateException();
      }
      removeIndex = -1;
      knownVersion = version;
    }

    private void checkVersion() {
      if (version != knownVersion) throw new ConcurrentModificationException();
    }
  }
}
