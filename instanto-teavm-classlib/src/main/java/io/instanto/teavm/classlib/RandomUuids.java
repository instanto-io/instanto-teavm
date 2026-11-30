/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import java.util.UUID;
import org.teavm.classlib.PlatformDetector;
import org.teavm.jso.JSBody;

/**
 * The body of {@code UUID.randomUUID()}, which {@link ClasslibAdditions} puts in place of TeaVM's.
 * TeaVM calls {@code crypto.randomUUID()} whenever a {@code crypto} object exists, but browsers
 * provide that function only on secure pages (HTTPS or localhost). On a page served over plain HTTP
 * from another address, {@code crypto} exists without it, and the call throws. This uses {@code
 * crypto.randomUUID()} only when it is a function, and otherwise TeaVM's own fallback.
 */
public final class RandomUuids {
  private RandomUuids() {}

  /** {@code UUID.randomUUID()}. */
  public static UUID random() {
    if (PlatformDetector.isJavaScript() && hasRandomUuid()) {
      return UUID.fromString(randomUuid());
    }
    return UUID.fromString(
        s4() + s4() + "-" + s4() + "-" + s4() + "-" + s4() + "-" + s4() + s4() + s4());
  }

  private static String s4() {
    return Integer.toString((int) Math.floor((1 + Math.random()) * 65536), 16).substring(1);
  }

  @JSBody(
      script =
          "return typeof crypto !== 'undefined' && crypto !== null"
              + " && typeof crypto.randomUUID === 'function';")
  private static native boolean hasRandomUuid();

  @JSBody(script = "return crypto.randomUUID();")
  private static native String randomUuid();
}
