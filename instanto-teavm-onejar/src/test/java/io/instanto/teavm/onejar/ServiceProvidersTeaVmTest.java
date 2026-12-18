/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.onejar;

import static org.junit.Assert.assertEquals;

import io.instanto.teavm.onejar.fixture.Greeter;
import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.OnlyPlatform;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;
import org.teavm.junit.TestPlatform;

/**
 * Compiles a service with a JVM provider TeaVM cannot compile. The build succeeds only because the
 * plugin empties the provider's class and the filter leaves it out of {@code ServiceLoader}.
 */
@RunWith(TeaVMTestRunner.class)
@SkipJVM
@OnlyPlatform({TestPlatform.JAVASCRIPT, TestPlatform.WEBASSEMBLY_GC})
public class ServiceProvidersTeaVmTest {
  @Test
  public void onlyTheBrowserProviderIsLoaded() {
    assertEquals(List.of("browser"), greetings());
  }

  static List<String> greetings() {
    List<String> greetings = new ArrayList<>();
    for (Greeter greeter : ServiceLoader.load(Greeter.class)) {
      greetings.add(greeter.greeting());
    }
    return greetings;
  }
}
