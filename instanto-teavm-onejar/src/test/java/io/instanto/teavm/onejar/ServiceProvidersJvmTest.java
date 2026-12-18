/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.onejar;

import static org.junit.Assert.assertEquals;

import java.util.List;
import org.junit.Test;

/** The same fixture on the JVM, where nothing is pruned. */
public class ServiceProvidersJvmTest {
  @Test
  public void bothProvidersAreLoaded() {
    assertEquals(List.of("jvm", "browser"), ServiceProvidersTeaVmTest.greetings());
  }
}
