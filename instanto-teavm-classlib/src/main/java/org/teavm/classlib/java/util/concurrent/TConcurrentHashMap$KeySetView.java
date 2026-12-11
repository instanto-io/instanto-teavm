/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.teavm.classlib.java.util.concurrent;

import java.util.AbstractSet;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TeaVM class-library stand-in for {@code ConcurrentHashMap.KeySetView}. The JDK implementation
 * cannot be reused: TeaVM's class library is a clean reimplementation, and this view must work
 * against TeaVM's map internals.
 */
public class TConcurrentHashMap$KeySetView extends AbstractSet<Object> {
  private final ConcurrentHashMap<Object, Object> map;

  public TConcurrentHashMap$KeySetView(ConcurrentHashMap<Object, Object> map) {
    this.map = map;
  }

  public Object getMappedValue() {
    return Boolean.TRUE;
  }

  public ConcurrentHashMap<Object, Object> getMap() {
    return map;
  }

  @Override
  public int size() {
    return map.size();
  }

  @Override
  public boolean isEmpty() {
    return map.isEmpty();
  }

  @Override
  public boolean contains(Object value) {
    return map.containsKey(value);
  }

  @Override
  public Iterator<Object> iterator() {
    // Through Map: on ConcurrentHashMap itself javac would call the JDK's keySet(), which returns
    // a KeySetView and which TeaVM's map does not have.
    Map<Object, Object> entries = map;
    return entries.keySet().iterator();
  }

  @Override
  public boolean add(Object value) {
    return map.put(value, Boolean.TRUE) == null;
  }

  @Override
  public boolean remove(Object value) {
    return map.remove(value) != null;
  }

  @Override
  public void clear() {
    map.clear();
  }
}
