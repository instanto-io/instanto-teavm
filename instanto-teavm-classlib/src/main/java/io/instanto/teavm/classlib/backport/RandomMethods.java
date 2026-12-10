/*
 * Copyright 2026 Ethan Resnick, Carl Stainton
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib.backport;

/** Method template for java.util.Random; only nextInt(int) is installed. */
public abstract class RandomMethods {
  protected abstract int next(int bits);

  // Adapted from ethanresnick/teavm c6993e5cc. Keep virtual next(bits) for subclasses.
  public int nextInt(int bound) {
    if (bound <= 0) throw new IllegalArgumentException("bound must be positive");
    int value = next(31);
    int mask = bound - 1;
    if ((bound & mask) == 0) {
      return value >> Integer.numberOfLeadingZeros(bound);
    }
    int candidate = value;
    value = candidate % bound;
    while (candidate - value + mask < 0) {
      candidate = next(31);
      value = candidate % bound;
    }
    return value;
  }
}
