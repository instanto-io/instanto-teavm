/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.math.BigDecimal;
import java.util.FormatFlagsConversionMismatchException;
import java.util.IllegalFormatConversionException;
import java.util.IllegalFormatFlagsException;
import java.util.Locale;
import java.util.MissingFormatWidthException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.TeaVMTestRunner;

/**
 * The {@code e}, {@code E}, {@code g} and {@code G} conversions give what the JDK gives. Each
 * expected string was printed by {@code String.format} on JDK 21, and these tests also run on the
 * JVM, where they check the expectations themselves.
 *
 * <p>Subnormal doubles are left out: TeaVM's {@code Double.toString} gives them more digits than
 * the JDK's shortest form, so {@code %e} of {@code Double.MIN_VALUE} reads {@code 4.940656e-324}
 * rather than {@code 4.900000e-324}.
 */
@RunWith(TeaVMTestRunner.class)
public class ScientificFormatTest {

  @Test
  public void formatsAsTheJdkDoes() {
    java.util.List<String> mismatches = new java.util.ArrayList<>();
    check(mismatches, "1.234568e+04", String.format(Locale.US, "%e", 12345.678));
    check(mismatches, "1.23e-05", String.format(Locale.US, "%.2e", 1.234e-5));
    check(mismatches, "-1.235E-04", String.format(Locale.US, "%.3E", -0.000123456));
    check(mismatches, "0.000000e+00", String.format(Locale.US, "%e", 0.0));
    check(mismatches, "-0.000000e+00", String.format(Locale.US, "%e", -0.0));
    check(mismatches, "6e+00", String.format(Locale.US, "%.0e", 5.5));
    check(mismatches, "6.e+00", String.format(Locale.US, "%#.0e", 5.5));
    check(mismatches, "3e+00", String.format(Locale.US, "%.0e", 2.5));
    check(mismatches, "2.5e-01", String.format(Locale.US, "%.1e", 0.25));
    check(mismatches, "+3.00e+00", String.format(Locale.US, "%+.2e", 3.0));
    check(mismatches, " 3.00e+00", String.format(Locale.US, "% .2e", 3.0));
    check(mismatches, "   3.142e+00", String.format(Locale.US, "%12.3e", 3.14159));
    check(mismatches, "3.142e+00   ", String.format(Locale.US, "%-12.3e", 3.14159));
    check(mismatches, "-003.142e+00", String.format(Locale.US, "%012.3e", -3.14159));
    check(mismatches, "(3.00e+00)", String.format(Locale.US, "%(.2e", -3.0));
    check(mismatches, "  (3.00e+00)", String.format(Locale.US, "%(12.2e", -3.0));
    check(mismatches, "NaN", String.format(Locale.US, "%e", Double.NaN));
    check(mismatches, "Infinity", String.format(Locale.US, "%e", Double.POSITIVE_INFINITY));
    check(mismatches, "+Infinity", String.format(Locale.US, "%+e", Double.POSITIVE_INFINITY));
    check(mismatches, "-Infinity", String.format(Locale.US, "%e", Double.NEGATIVE_INFINITY));
    check(mismatches, "INFINITY", String.format(Locale.US, "%E", Double.POSITIVE_INFINITY));
    check(mismatches, "     NaN", String.format(Locale.US, "%08e", Double.NaN));
    check(mismatches, "(Infinity)", String.format(Locale.US, "%(e", Double.NEGATIVE_INFINITY));
    check(mismatches, "1.00e+300", String.format(Locale.US, "%.2e", 1.0e300));
    check(mismatches, "1.100000e+00", String.format(Locale.US, "%e", 1.1f));
    check(mismatches, "1.23e+04", String.format(Locale.US, "%.2e", new BigDecimal("12345")));
    check(mismatches, "null", String.format(Locale.US, "%e", (Object) null));
    check(mismatches, "1.000e+01", String.format(Locale.US, "%.3e", 9.9996));
    check(mismatches, "1.234568e+08", String.format(Locale.US, "%e", 123456789.0));
    check(mismatches, "12345.7", String.format(Locale.US, "%g", 12345.678));
    check(mismatches, "0.000123400", String.format(Locale.US, "%g", 0.0001234));
    check(mismatches, "1.00000e-05", String.format(Locale.US, "%g", 1.0e-5));
    check(mismatches, "1.00000E+10", String.format(Locale.US, "%G", 1e10));
    check(mismatches, "1.23e+06", String.format(Locale.US, "%.3g", 1234567.0));
    check(mismatches, "0.00000", String.format(Locale.US, "%g", 0.0));
    check(mismatches, "0.5", String.format(Locale.US, "%.0g", 0.5));
    check(mismatches, "100000", String.format(Locale.US, "%g", 100000.0));
    check(mismatches, "1.00000e+06", String.format(Locale.US, "%g", 999999.5));
    check(mismatches, "1.23457e+06", String.format(Locale.US, "%,g", 1234567.0));
    check(mismatches, "1,234,567.000", String.format(Locale.US, "%,.10g", 1234567.0));
    check(mismatches, "-9.99900e-05", String.format(Locale.US, "%g", -0.00009999));
    check(mismatches, "NaN", String.format(Locale.US, "%g", Double.NaN));
    check(mismatches, "      3.14", String.format(Locale.US, "%10.3g", 3.14159));
    check(mismatches, "3.14      |", String.format(Locale.US, "%-10.3g|", 3.14159));
    check(mismatches, "-000003.14", String.format(Locale.US, "%010.3g", -3.14159));
    check(
        mismatches, "x=3.14e-04, n=5", String.format(Locale.US, "%s=%.2e, n=%d", "x", 0.000314, 5));
    assertEquals("", String.join("\n", mismatches));
  }

  @Test
  public void refusesWhatTheJdkRefuses() {
    expectFailure(
        FormatFlagsConversionMismatchException.class, () -> String.format(Locale.US, "%,e", 1.0));
    expectFailure(
        FormatFlagsConversionMismatchException.class, () -> String.format(Locale.US, "%#g", 1.0));
    expectFailure(IllegalFormatConversionException.class, () -> String.format(Locale.US, "%e", 1));
    expectFailure(MissingFormatWidthException.class, () -> String.format(Locale.US, "%-e", 1.0));
    expectFailure(IllegalFormatFlagsException.class, () -> String.format(Locale.US, "%+ e", 1.0));
    expectFailure(IllegalFormatFlagsException.class, () -> String.format(Locale.US, "%0-8e", 1.0));
  }

  /**
   * The decimal and grouping separators come from the locale, as for TeaVM's own {@code %f}. Which
   * locales have data in a TeaVM build is chosen when it is built, so this compares with {@code %f}
   * rather than with fixed text.
   */
  @Test
  public void usesTheLocalesSeparatorsAsPercentFDoes() {
    Locale germany = Locale.GERMANY;
    char separator = String.format(germany, "%.1f", 1.5).charAt(1);
    assertEquals("1" + separator + "23e+03", String.format(germany, "%.2e", 1234.5));
    assertEquals("1234" + separator + "50", String.format(germany, "%g", 1234.5));
  }

  @Test
  public void leavesOtherConversionsToTeaVm() {
    assertEquals("3.14 42 x", String.format(Locale.US, "%.2f %d %s", 3.14159, 42, "x"));
  }

  private static void check(java.util.List<String> mismatches, String expected, String actual) {
    if (!expected.equals(actual)) {
      mismatches.add("expected [" + expected + "] but was [" + actual + "]");
    }
  }

  private static void expectFailure(Class<? extends RuntimeException> type, Runnable action) {
    try {
      action.run();
    } catch (RuntimeException e) {
      if (type.isInstance(e)) {
        return;
      }
      fail("expected " + type.getSimpleName() + " but got " + e);
    }
    fail("expected " + type.getSimpleName());
  }
}
