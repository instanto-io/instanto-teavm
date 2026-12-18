/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.onejar;

import org.teavm.classlib.ServiceLoaderFilter;

/**
 * Leaves the JVM-only providers of OneJar libraries out of {@code ServiceLoader} in TeaVM builds.
 *
 * <p>TeaVM compiles every provider a {@code META-INF/services} file lists. A OneJar library may
 * list a JVM provider next to a TeaVM one; this filter drops the JVM provider, whose class {@link
 * JvmTargetPruningTransformer} empties anyway. TeaVM finds the filter as a service, and creates it
 * without access to the compiler's properties, so only the system property {@value
 * OneJarPlugin#PROPERTY} turns it off.
 */
public final class JvmProviderFilter implements ServiceLoaderFilter {
  private final TargetPlatformIndex targets;

  /** Called by TeaVM, which finds the filter through {@code META-INF/services}. */
  public JvmProviderFilter() {
    this(
        OneJarPlugin.enabled(null)
            ? TargetPlatformIndex.load(JvmProviderFilter.class.getClassLoader())
            : TargetPlatformIndex.EMPTY);
  }

  JvmProviderFilter(TargetPlatformIndex targets) {
    this.targets = targets;
  }

  @Override
  public boolean apply(String serviceType, String implementation) {
    return !targets.isJvm(implementation);
  }
}
