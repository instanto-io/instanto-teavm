/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.AbstractCollection;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.TeaVMTestRunner;

/**
 * {@code Collection.parallelStream()} gives the collection's elements under TeaVM; on the JVM it is
 * the JDK's own. Order is checked through {@code toList()}, which keeps encounter order for
 * parallel streams too.
 */
@RunWith(TeaVMTestRunner.class)
public class CollectionParallelStreamTest {

  @Test
  public void streamsAList() {
    List<String> values = new ArrayList<>(List.of("a", "b", "c"));
    assertEquals(List.of("A", "B", "C"), values.parallelStream().map(String::toUpperCase).toList());
  }

  @Test
  public void streamsASetThroughTheCollectionType() {
    Collection<Integer> values = new LinkedHashSet<>(List.of(3, 1, 2));
    assertEquals(6, values.parallelStream().mapToInt(Integer::intValue).sum());
    Set<Integer> collected = values.parallelStream().collect(Collectors.toSet());
    assertEquals(Set.of(1, 2, 3), collected);
  }

  @Test
  public void matchesAsHttpServletDoes() {
    // HttpServlet.isSensitiveHeader searches a list of header names this way.
    List<String> sensitive = List.of("authorization", "cookie", "x-forwarded");
    assertTrue(sensitive.parallelStream().anyMatch(name -> name.equalsIgnoreCase("Cookie")));
    assertFalse(sensitive.parallelStream().anyMatch(name -> name.equalsIgnoreCase("Accept")));
  }

  @Test
  public void anEmptyCollectionGivesAnEmptyStream() {
    assertEquals(0, new ArrayList<String>().parallelStream().count());
  }

  @Test
  public void usesTheCollectionsOwnSpliterator() {
    Collection<String> values = new TwoElements();
    assertEquals(List.of("first", "second"), values.parallelStream().toList());
  }

  /** A collection that is not one of the class library's, so only its iterator defines it. */
  private static final class TwoElements extends AbstractCollection<String> {
    @Override
    public Iterator<String> iterator() {
      return List.of("first", "second").iterator();
    }

    @Override
    public int size() {
      return 2;
    }
  }
}
