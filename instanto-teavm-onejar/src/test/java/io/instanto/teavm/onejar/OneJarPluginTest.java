/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.onejar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.teavm.model.ClassHolderTransformer;
import org.teavm.vm.spi.TeaVMHost;

public class OneJarPluginTest {
  private String previousProperty;

  @Before
  public void isolateSystemProperty() {
    previousProperty = System.getProperty(OneJarPlugin.PROPERTY);
    System.clearProperty(OneJarPlugin.PROPERTY);
  }

  @After
  public void restoreSystemProperty() {
    if (previousProperty == null) {
      System.clearProperty(OneJarPlugin.PROPERTY);
    } else {
      System.setProperty(OneJarPlugin.PROPERTY, previousProperty);
    }
  }

  @Test
  public void installsThePruningTransformerByDefault() {
    List<Object> added = new ArrayList<>();
    new OneJarPlugin().install(host(new Properties(), added));
    assertEquals(1, added.size());
    assertTrue(added.get(0) instanceof JvmTargetPruningTransformer);
  }

  @Test
  public void theCompilerPropertyTurnsItOffAndOverridesTheSystemProperty() {
    System.setProperty(OneJarPlugin.PROPERTY, "true");
    Properties properties = new Properties();
    properties.setProperty(OneJarPlugin.PROPERTY, "false");
    List<Object> added = new ArrayList<>();
    new OneJarPlugin().install(host(properties, added));
    assertTrue(added.isEmpty());
  }

  @Test
  public void theSystemPropertyTurnsItOff() {
    System.setProperty(OneJarPlugin.PROPERTY, "false");
    List<Object> added = new ArrayList<>();
    new OneJarPlugin().install(host(new Properties(), added));
    assertTrue(added.isEmpty());
  }

  @Test
  public void otherValuesAreRejected() {
    System.setProperty(OneJarPlugin.PROPERTY, "yes");
    assertThrows(
        IllegalArgumentException.class,
        () -> new OneJarPlugin().install(host(new Properties(), new ArrayList<>())));
  }

  @Test
  public void theFilterDropsOnlyJvmProviders() {
    JvmProviderFilter filter = new JvmProviderFilter();
    String service = "io.instanto.teavm.onejar.fixture.Greeter";
    assertFalse(filter.apply(service, "io.instanto.teavm.onejar.fixture.jvm.JvmGreeter"));
    assertTrue(filter.apply(service, "io.instanto.teavm.onejar.fixture.teavm.BrowserGreeter"));
  }

  @Test
  public void theSystemPropertyTurnsTheFilterOff() {
    System.setProperty(OneJarPlugin.PROPERTY, "false");
    assertTrue(
        new JvmProviderFilter()
            .apply(
                "io.instanto.teavm.onejar.fixture.Greeter",
                "io.instanto.teavm.onejar.fixture.jvm.JvmGreeter"));
  }

  private static TeaVMHost host(Properties properties, List<Object> added) {
    ClassLoader loader = OneJarPluginTest.class.getClassLoader();
    return (TeaVMHost)
        Proxy.newProxyInstance(
            loader,
            new Class<?>[] {TeaVMHost.class},
            (proxy, method, args) ->
                switch (method.getName()) {
                  case "getProperties" -> properties;
                  case "getClassLoader" -> loader;
                  case "add" -> {
                    if (args.length == 1 && args[0] instanceof ClassHolderTransformer) {
                      added.add(args[0]);
                      yield null;
                    }
                    throw new UnsupportedOperationException(method.toString());
                  }
                  default -> throw new UnsupportedOperationException(method.toString());
                });
  }
}
