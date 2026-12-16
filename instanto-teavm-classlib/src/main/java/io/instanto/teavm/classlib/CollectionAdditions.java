/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import java.util.Collection;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/** The bodies of {@code Collection} methods TeaVM lacks; {@link ClasslibAdditions} calls them. */
public final class CollectionAdditions {
  private CollectionAdditions() {}

  /**
   * {@code Collection.parallelStream()}, with the JDK's default body. TeaVM runs on one thread and
   * its {@code StreamSupport} ignores the parallel flag, so the stream is sequential; the JDK
   * allows that.
   */
  public static <E> Stream<E> parallelStream(Collection<E> collection) {
    return StreamSupport.stream(collection.spliterator(), true);
  }
}
