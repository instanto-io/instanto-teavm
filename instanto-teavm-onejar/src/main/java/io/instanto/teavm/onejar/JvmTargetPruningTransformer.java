/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.onejar;

import org.teavm.model.ClassHolder;
import org.teavm.model.ClassHolderTransformer;
import org.teavm.model.ClassHolderTransformerContext;

/**
 * Empties the JVM-only classes of OneJar libraries before TeaVM analyses them.
 *
 * <p>Browser code never references these classes directly; the OneJar boundary checks see to that.
 * TeaVM can still reach them indirectly, because it considers every implementation of an interface
 * on the classpath when it resolves a call. Removing a JVM-only class's supertypes, fields and
 * methods closes that path, so its JVM APIs never reach the compiler. The target-platform indexes
 * the libraries carry decide which classes are JVM-only; package names have no effect.
 */
public final class JvmTargetPruningTransformer implements ClassHolderTransformer {
  private final TargetPlatformIndex targets;

  /** Reads the indexes visible to the given class loader, normally TeaVM's. */
  public JvmTargetPruningTransformer(ClassLoader loader) {
    this(TargetPlatformIndex.load(loader));
  }

  JvmTargetPruningTransformer(TargetPlatformIndex targets) {
    this.targets = targets;
  }

  @Override
  public void transformClass(ClassHolder cls, ClassHolderTransformerContext context) {
    if (!targets.isJvm(cls.getName())) {
      return;
    }
    cls.getInterfaces().clear();
    cls.getGenericInterfaces().clear();
    cls.setParent(Object.class.getName());
    cls.setGenericParent(null);
    cls.removeAllMethods();
    cls.removeAllFields();
  }
}
