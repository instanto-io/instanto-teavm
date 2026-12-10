/*
 * Copyright 2026 Carl Stainton
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import java.util.HashSet;
import java.util.Set;
import org.teavm.model.ClassHolder;
import org.teavm.model.ClassHolderTransformerContext;
import org.teavm.model.ReferenceCache;
import org.teavm.model.util.ModelUtils;
import org.teavm.parsing.ClassRefsRenamer;

/** Copies explicitly selected Java method templates into TeaVM's existing class models. */
final class MethodBackport {
  private MethodBackport() {}

  static ClassHolder read(
      ClassHolderTransformerContext context,
      String template,
      String sourceRoot,
      String targetRoot) {
    var source = context.getHierarchy().getClassSource().get(template);
    if (source == null)
      throw new IllegalStateException("Missing classlib backport template " + template);
    var renamer =
        new ClassRefsRenamer(
            new ReferenceCache(),
            name ->
                name.equals(sourceRoot) || name.startsWith(sourceRoot + "$")
                    ? targetRoot + name.substring(sourceRoot.length())
                    : name);
    return renamer.rename(ModelUtils.copyClass(source));
  }

  static void install(ClassHolder target, ClassHolder template, Set<String> methods) {
    install(target, template, methods, Set.of());
  }

  static void install(
      ClassHolder target, ClassHolder template, Set<String> methods, Set<String> additions) {
    // A layout change must fail during compilation, before a private field access is miscompiled.
    for (var field : template.getFields()) {
      if (field.getInitialValue() != null) continue; // Compile-time constants are inlined.
      var existing = target.getField(field.getName());
      if (existing == null || !existing.getType().equals(field.getType())) {
        throw new IllegalStateException(
            "TeaVM classlib layout changed: " + target.getName() + "." + field.getName());
      }
    }
    var remaining = new HashSet<>(methods);
    for (var method : template.getMethods()) {
      if (!methods.contains(method.getName())) continue;
      if (!additions.contains(method.getName())
          && target.getMethod(method.getDescriptor()) == null) {
        throw new IllegalStateException(
            "TeaVM classlib method changed: " + target.getName() + "." + method.getDescriptor());
      }
      target.addMethod(ModelUtils.copyMethod(method));
      remaining.remove(method.getName());
    }
    if (!remaining.isEmpty()) {
      throw new IllegalStateException(
          "Missing backport methods for " + target.getName() + ": " + remaining);
    }
  }
}
