/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package org.teavm.junit;

import java.util.ArrayList;
import java.util.List;
import org.junit.runner.Description;
import org.junit.runners.model.FrameworkMethod;
import org.junit.runners.model.Statement;

final class TestEntryPoint {
  static final String INVOCATION_FAILURES_START = "@@teavm-invocation-failures@@";
  static final String INVOCATION_FAILURE_PREFIX = "@@teavm-invocation-failure#";
  static final String INVOCATION_FAILURES_END = "@@teavm-invocation-failures-end@@";

  private static Object testCase;

  /**
   * Set by generated {@link #launchers} code for tests where every invocation is reported
   * separately (Jupiter parameterized tests). In this case all invocations run even if some of them
   * fail, and failures are reported together, see {@link #reportInvocationFailures(List, List)}.
   */
  private static boolean collectInvocationFailures;

  /**
   * Set by generated {@link #launchers} code when every invocation must run against a fresh test
   * instance, like Jupiter does by default.
   */
  private static boolean instancePerInvocation;

  private TestEntryPoint() {}

  @SuppressWarnings("java:S112")
  public static void run(String name) throws Throwable {
    List<Launcher> launchers = new ArrayList<>();
    testCase = createTestCase();
    launchers(name, launchers);
    if (!collectInvocationFailures) {
      for (Launcher launcher : launchers) {
        launch(launcher, name);
      }
      return;
    }

    List<Integer> failedIndexes = new ArrayList<>();
    List<Throwable> failures = new ArrayList<>();
    for (int i = 0; i < launchers.size(); ++i) {
      try {
        if (instancePerInvocation && i > 0) {
          testCase = createTestCase();
        }
        launch(launchers.get(i), name);
      } catch (Throwable e) {
        failedIndexes.add(i);
        failures.add(e);
      }
    }
    if (!failures.isEmpty()) {
      reportInvocationFailures(failedIndexes, failures);
    }
  }

  /** Runs one test invocation inside the test case's rules, with its before and after methods. */
  private static void launch(Launcher launcher, String name) throws Throwable {
    applyRules(new LaunchStatement(launcher), name).evaluate();
  }

  /**
   * Encodes failures of individual invocations into a message of a single exception. Message is the
   * only part of an exception that reliably survives the trip from every backend back to the JVM,
   * where {@link InvocationResults} decodes it.
   */
  private static void reportInvocationFailures(List<Integer> indexes, List<Throwable> failures) {
    StringBuilder sb = new StringBuilder();
    sb.append(failures.size())
        .append(" invocation(s) failed\n")
        .append(INVOCATION_FAILURES_START)
        .append('\n');
    for (int i = 0; i < failures.size(); ++i) {
      sb.append(INVOCATION_FAILURE_PREFIX).append(indexes.get(i)).append("@@\n");
      printStackTrace(failures.get(i), sb);
    }
    sb.append(INVOCATION_FAILURES_END);
    throw new AssertionError(sb.toString());
  }

  static void printStackTrace(Throwable e, StringBuilder sb) {
    sb.append(e.getClass().getName());
    String message = e.getLocalizedMessage();
    if (message != null) {
      sb.append(": ").append(message);
    }
    sb.append("\n");
    StackTraceElement[] stackTrace = e.getStackTrace();
    if (stackTrace != null) {
      for (StackTraceElement element : stackTrace) {
        sb.append("\tat ").append(element).append("\n");
      }
    }
    if (e.getCause() != null && e.getCause() != e) {
      sb.append("Caused by: ");
      printStackTrace(e.getCause(), sb);
    }
  }

  private static native Object createTestCase();

  @SuppressWarnings("java:S3398") // Synthesized by TestEntryPointTransformer
  private static native void before();

  @SuppressWarnings("java:S112")
  private static native void launchers(String name, List<Launcher> result) throws Throwable;

  @SuppressWarnings("java:S3398") // Synthesized by TestEntryPointTransformer
  private static native void after();

  /** Wraps the statement in the test case's rules, and returns it unchanged when there are none. */
  private static native Statement applyRules(Statement base, String name);

  /**
   * Builds the {@code FrameworkMethod} a {@code MethodRule} is given.
   *
   * <p>{@code name} arrives qualified — as {@code pkg.Cls.test} or a TeaVM method reference such as
   * {@code pkg.Cls::test()V} depending on the launch path — so the simple name is taken from it and
   * resolved against the running test instance. Test methods are made reflectable by the module's
   * {@code ReflectionPolicy}; inherited ones are found by walking the superclass chain.
   */
  static FrameworkMethod frameworkMethod(Object target, String name) {
    String simpleName = simpleMethodName(name);
    for (Class<?> cls = target.getClass(); cls != null; cls = cls.getSuperclass()) {
      try {
        return new FrameworkMethod(cls.getDeclaredMethod(simpleName));
      } catch (NoSuchMethodException notHere) {
        // Search superclass
      }
    }
    throw new IllegalStateException(
        "Could not resolve test method "
            + simpleName
            + " on "
            + target.getClass().getName()
            + ". A MethodRule needs that method to be reflectable.");
  }

  /**
   * Reduces the launcher's method identifier to a plain method name.
   *
   * <p>It arrives qualified — as {@code pkg.Cls.test} or a TeaVM method reference such as {@code
   * pkg.Cls::test()V} depending on the launch path. Rules see this through {@code
   * Description.getMethodName()} and {@code FrameworkMethod.getName()}, both of which report the
   * simple name on the JVM, so it is normalised once here.
   */
  static String simpleMethodName(String name) {
    String simpleName = name == null ? "" : name;
    int separator = simpleName.indexOf("::");
    if (separator >= 0) {
      simpleName = simpleName.substring(separator + 2);
    }
    int parenthesis = simpleName.indexOf('(');
    if (parenthesis >= 0) {
      simpleName = simpleName.substring(0, parenthesis);
    }
    int lastDot = simpleName.lastIndexOf('.');
    if (lastDot >= 0) {
      simpleName = simpleName.substring(lastDot + 1);
    }
    return simpleName;
  }

  static Description describe(String className, String name) {
    String simpleName = simpleMethodName(name);
    return Description.createTestDescription(
        className, simpleName.isEmpty() ? className : simpleName);
  }

  @SuppressWarnings("java:S112")
  public static void main(String[] args) throws Throwable {
    run(args.length == 1 ? args[0] : null);
  }

  interface Launcher {
    @SuppressWarnings("java:S112")
    void launch(Object testCase) throws Throwable;
  }

  private static final class LaunchStatement extends Statement {
    private final Launcher launcher;

    LaunchStatement(Launcher launcher) {
      this.launcher = launcher;
    }

    @Override
    @SuppressWarnings({
      "java:S112",
      "java:S1181"
    }) // Must handle Throwable for test assertion errors
    public void evaluate() throws Throwable {
      before();
      Throwable failure = null;
      try {
        launcher.launch(testCase);
      } catch (Throwable e) {
        failure = e;
      }
      try {
        after();
      } catch (Throwable e) {
        if (failure == null) {
          failure = e;
        } else {
          failure.addSuppressed(e);
        }
      }
      if (failure != null) {
        throw failure;
      }
    }
  }
}
