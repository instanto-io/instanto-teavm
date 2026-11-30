/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.UUID;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.jso.JSBody;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;

/**
 * {@code UUID.randomUUID()} works with and without the browser's {@code crypto.randomUUID()}, which
 * only secure pages have.
 */
@RunWith(TeaVMTestRunner.class)
public class RandomUuidTest {

  @Test
  public void givesAUuidWhereTheBrowserProvidesOne() {
    assertUuid(UUID.randomUUID().toString());
    assertNotEquals(UUID.randomUUID(), UUID.randomUUID());
  }

  @Test
  @SkipJVM
  public void givesAUuidOnAPageWithoutCryptoRandomUuid() {
    hideRandomUuid();
    try {
      assertUuid(UUID.randomUUID().toString());
      assertNotEquals(UUID.randomUUID(), UUID.randomUUID());
    } finally {
      restoreRandomUuid();
    }
  }

  private static void assertUuid(String value) {
    assertTrue(
        value, value.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"));
  }

  /** As on a page that is not a secure context, where {@code crypto} has no randomUUID. */
  @JSBody(script = "crypto.randomUUID = undefined;")
  private static native void hideRandomUuid();

  @JSBody(script = "delete crypto.randomUUID;")
  private static native void restoreRandomUuid();
}
