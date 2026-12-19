/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.onejar.fixture;

/** A portable service with one provider per platform. */
public interface Greeter {
  String greeting();
}
