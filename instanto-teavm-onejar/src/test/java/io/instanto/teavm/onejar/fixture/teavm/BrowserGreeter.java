/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.onejar.fixture.teavm;

import io.instanto.teavm.onejar.fixture.Greeter;

/** The provider TeaVM builds keep. */
public final class BrowserGreeter implements Greeter {
  @Override
  public String greeting() {
    return "browser";
  }
}
