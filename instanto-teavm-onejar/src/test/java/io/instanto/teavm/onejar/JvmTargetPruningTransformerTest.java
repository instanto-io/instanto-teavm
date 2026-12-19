/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.onejar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.teavm.model.ClassHolder;
import org.teavm.model.FieldHolder;
import org.teavm.model.MethodDescriptor;
import org.teavm.model.MethodHolder;
import org.teavm.model.ValueType;

public class JvmTargetPruningTransformerTest {
  private final JvmTargetPruningTransformer transformer =
      new JvmTargetPruningTransformer(JvmTargetPruningTransformerTest.class.getClassLoader());

  @Test
  public void emptiesJvmClasses() {
    ClassHolder cls = sample("io.instanto.teavm.onejar.fixture.jvm.JvmGreeter");

    transformer.transformClass(cls, null);

    assertEquals(Object.class.getName(), cls.getParent());
    assertTrue(cls.getInterfaces().isEmpty());
    assertTrue(cls.getMethods().isEmpty());
    assertTrue(cls.getFields().isEmpty());
  }

  @Test
  public void leavesOtherClassesAlone() {
    ClassHolder cls = sample("io.instanto.teavm.onejar.fixture.teavm.BrowserGreeter");

    transformer.transformClass(cls, null);

    assertEquals("io.instanto.teavm.onejar.fixture.Base", cls.getParent());
    assertEquals(1, cls.getInterfaces().size());
    assertFalse(cls.getMethods().isEmpty());
    assertFalse(cls.getFields().isEmpty());
  }

  private static ClassHolder sample(String name) {
    ClassHolder cls = new ClassHolder(name);
    cls.setParent("io.instanto.teavm.onejar.fixture.Base");
    cls.getInterfaces().add("io.instanto.teavm.onejar.fixture.Greeter");
    cls.addMethod(
        new MethodHolder(new MethodDescriptor("greeting", ValueType.object("java.lang.String"))));
    cls.addField(new FieldHolder("client"));
    return cls;
  }
}
