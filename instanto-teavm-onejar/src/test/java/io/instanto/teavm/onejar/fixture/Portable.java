/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.onejar.fixture;

/** A portable class whose nested class the index marks as JVM-only. */
public final class Portable {
  private Portable() {}

  /** Marked JVM-only by a class entry in the test index. */
  public static final class JvmInner {}
}
