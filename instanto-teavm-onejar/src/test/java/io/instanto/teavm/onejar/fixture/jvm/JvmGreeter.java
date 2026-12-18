/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.onejar.fixture.jvm;

import io.instanto.teavm.onejar.fixture.Greeter;

/** Uses an API TeaVM's class library does not have, so TeaVM cannot compile it. */
public final class JvmGreeter implements Greeter {
  @Override
  public String greeting() {
    return ProcessHandle.current().pid() > 0 ? "jvm" : "no process";
  }
}
