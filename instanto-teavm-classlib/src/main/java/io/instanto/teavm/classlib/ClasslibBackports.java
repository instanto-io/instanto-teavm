/*
 * Copyright 2026 Carl Stainton
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import io.instanto.teavm.classlib.backport.PriorityQueueMethods;
import io.instanto.teavm.classlib.backport.RandomMethods;
import java.util.Set;
import org.teavm.model.ClassHolder;
import org.teavm.model.ClassHolderTransformer;
import org.teavm.model.ClassHolderTransformerContext;

final class ClasslibBackports implements ClassHolderTransformer {
  @Override
  public void transformClass(ClassHolder cls, ClassHolderTransformerContext context) {
    switch (cls.getName()) {
      case "java.util.Random" -> {
        String source = RandomMethods.class.getName();
        // TeaVM's Random inherits RandomGenerator's default; Random specifies its own algorithm.
        MethodBackport.install(
            cls,
            MethodBackport.read(context, source, source, cls.getName()),
            Set.of("nextInt"),
            Set.of("nextInt"));
      }
      case "java.util.PriorityQueue" -> {
        String source = PriorityQueueMethods.class.getName();
        MethodBackport.install(
            cls,
            MethodBackport.read(context, source, source, cls.getName()),
            Set.of(
                "offer",
                "iterator",
                "removeAt",
                "instantoRemoveAt",
                "instantoSiftUp",
                "instantoSiftDown"),
            Set.of("instantoRemoveAt", "instantoSiftUp", "instantoSiftDown"));
        context.submit(
            MethodBackport.read(context, source + "$InstantoIterator", source, cls.getName()));
      }
      default -> {}
    }
  }
}
