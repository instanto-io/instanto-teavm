/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.teavm.jso.impl;

import java.util.Set;

/** What the compiler needs to know about boxed values; {@link JSBoxes} has the runtime code. */
final class JSBoxTypes {
  static final String CLASS = "org.teavm.jso.impl.JSBoxes";

  /** Box types converted where they are declared. */
  static final Set<String> DECLARED =
      Set.of(
          "java.lang.Double",
          "java.lang.Float",
          "java.lang.Integer",
          "java.lang.Short",
          "java.lang.Byte",
          "java.lang.Number",
          "java.lang.Boolean");

  /** Box types an {@code instanceof} test accepts a JavaScript number or boolean as. */
  static final Set<String> INSTANCE_OF =
      Set.of("java.lang.Double", "java.lang.Number", "java.lang.Boolean");

  private JSBoxTypes() {}
}
