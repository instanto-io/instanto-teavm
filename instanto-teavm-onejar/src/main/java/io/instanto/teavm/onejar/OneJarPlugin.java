/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.onejar;

import java.util.Properties;
import org.teavm.vm.spi.TeaVMHost;
import org.teavm.vm.spi.TeaVMPlugin;

/**
 * Prunes the JVM-only classes of OneJar libraries from every TeaVM build that has this module on
 * its classpath.
 *
 * <p>TeaVM finds the plugin through {@code META-INF/services}. With no target-platform index on the
 * classpath it changes nothing. Set the compiler property or system property {@value #PROPERTY} to
 * {@code false} to turn it off.
 */
public final class OneJarPlugin implements TeaVMPlugin {
  /** {@code true} (the default) or {@code false}. */
  public static final String PROPERTY = "instanto.teavm.onejar";

  @Override
  public void install(TeaVMHost host) {
    if (enabled(host.getProperties())) {
      host.add(new JvmTargetPruningTransformer(host.getClassLoader()));
    }
  }

  static boolean enabled(Properties compilerProperties) {
    String value = compilerProperties == null ? null : compilerProperties.getProperty(PROPERTY);
    if (value == null) {
      value = System.getProperty(PROPERTY, "true");
    }
    if (value.equals("true")) {
      return true;
    }
    if (value.equals("false")) {
      return false;
    }
    throw new IllegalArgumentException(PROPERTY + " must be true or false");
  }
}
