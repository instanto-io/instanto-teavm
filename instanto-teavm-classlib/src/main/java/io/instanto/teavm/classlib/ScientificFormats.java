/*
 * Copyright 2026 Carl Stainton
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package io.instanto.teavm.classlib;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormatSymbols;
import java.util.FormatFlagsConversionMismatchException;
import java.util.IllegalFormatConversionException;
import java.util.IllegalFormatFlagsException;
import java.util.Locale;
import java.util.MissingFormatWidthException;

/**
 * The {@code e}, {@code E}, {@code g} and {@code G} conversions of {@code java.util.Formatter},
 * which TeaVM's formatter does not have. {@link ClasslibAdditions} has TeaVM's formatter offer each
 * conversion here first, and keep its own handling of the others.
 *
 * <p>The results follow the JDK: the digits of the shortest decimal that reads back as the value,
 * rounded half up; an exponent of at least two digits; {@code %g} in fixed notation from 10⁻⁴ up to
 * 10<sup>precision</sup> after rounding, and in scientific notation otherwise; the flags {@code - +
 * space 0 ( # ,} where the JDK allows them; {@code NaN} and the infinities; {@code null}; and the
 * locale's decimal and grouping separators.
 */
public final class ScientificFormats {
  // The values of TeaVM's own format flags; see org.teavm.classlib.java.util.TFormattableFlags.
  static final int LEFT_JUSTIFY = 1;
  static final int ALTERNATE = 4;
  static final int SIGNED = 8;
  static final int LEADING_SPACE = 16;
  static final int ZERO_PADDED = 32;
  static final int GROUPING_SEPARATOR = 64;
  static final int PARENTHESIZED_NEGATIVE = 128;

  private static final BigDecimal SMALLEST_FIXED = new BigDecimal("0.0001");

  private ScientificFormats() {}

  /**
   * Writes {@code args[argumentIndex]} for {@code conversion} and returns true, or returns false
   * for a conversion this class does not handle, leaving it to TeaVM.
   */
  public static boolean write(
      Appendable out,
      Object[] args,
      int argumentIndex,
      char conversion,
      int flags,
      int width,
      int precision,
      Locale locale)
      throws IOException {
    boolean general = conversion == 'g' || conversion == 'G';
    if (!general && conversion != 'e' && conversion != 'E') {
      return false;
    }
    String text = format(args[argumentIndex], conversion, flags, width, precision, locale);
    out.append(text);
    return true;
  }

  static String format(
      Object arg, char conversion, int flags, int width, int precision, Locale locale) {
    boolean general = conversion == 'g' || conversion == 'G';
    checkFlags(conversion, general, flags, width);
    String text;
    if (arg == null) {
      text = "null";
    } else {
      text = number(arg, conversion, general, flags, width, precision, locale);
    }
    text = pad(text, flags, width);
    return conversion == 'E' || conversion == 'G' ? text.toUpperCase(Locale.ROOT) : text;
  }

  private static String number(
      Object arg,
      char conversion,
      boolean general,
      int flags,
      int width,
      int precision,
      Locale locale) {
    BigDecimal value;
    boolean negative;
    if (arg instanceof Double || arg instanceof Float) {
      double d = ((Number) arg).doubleValue();
      if (Double.isNaN(d)) {
        return "NaN";
      }
      if (Double.isInfinite(d)) {
        return signed("Infinity", d < 0, flags);
      }
      negative = d < 0 || (d == 0 && 1 / d < 0);
      String shortest =
          arg instanceof Float
              ? Float.toString(Math.abs((Float) arg))
              : Double.toString(Math.abs(d));
      value = new BigDecimal(shortest);
    } else if (arg instanceof BigDecimal) {
      BigDecimal decimal = (BigDecimal) arg;
      negative = decimal.signum() < 0;
      value = decimal.abs();
    } else {
      throw new IllegalFormatConversionException(conversion, arg.getClass());
    }
    char separator = locale == null ? '.' : new DecimalFormatSymbols(locale).getDecimalSeparator();
    String body =
        general
            ? general(value, precision, flags, separator, locale)
            : scientific(value, precision < 0 ? 6 : precision, flags, separator);
    String text = signed(body, negative, flags);
    if ((flags & ZERO_PADDED) != 0 && width > text.length()) {
      int digitsStart = negative || (flags & (SIGNED | LEADING_SPACE)) != 0 ? 1 : 0;
      StringBuilder zeros = new StringBuilder();
      for (int i = text.length(); i < width; i++) {
        zeros.append('0');
      }
      text = text.substring(0, digitsStart) + zeros + text.substring(digitsStart);
    }
    return text;
  }

  /** {@code d.ddde±xx} with {@code precision} digits after the point. */
  private static String scientific(BigDecimal value, int precision, int flags, char separator) {
    String digits;
    int exponent;
    if (value.signum() == 0) {
      digits = "0";
      exponent = 0;
    } else {
      BigDecimal rounded = significant(value, precision + 1);
      digits = rounded.unscaledValue().toString();
      exponent = digits.length() - 1 - rounded.scale();
    }
    StringBuilder out = new StringBuilder().append(digits.charAt(0));
    if (precision > 0 || (flags & ALTERNATE) != 0) {
      out.append(separator);
    }
    for (int i = 1; i <= precision; i++) {
      out.append(i < digits.length() ? digits.charAt(i) : '0');
    }
    out.append('e').append(exponent < 0 ? '-' : '+');
    int magnitude = Math.abs(exponent);
    if (magnitude < 10) {
      out.append('0');
    }
    return out.append(magnitude).toString();
  }

  /**
   * {@code precision} significant digits: in fixed notation when the rounded value is at least 10⁻⁴
   * and below 10<sup>precision</sup>, and in scientific notation otherwise.
   */
  private static String general(
      BigDecimal value, int precision, int flags, char separator, Locale locale) {
    int significant = precision < 0 ? 6 : Math.max(precision, 1);
    if (value.signum() == 0) {
      return fixed(BigDecimal.ZERO.setScale(significant - 1), flags, separator, locale);
    }
    BigDecimal rounded = significant(value, significant);
    if (rounded.compareTo(SMALLEST_FIXED) >= 0
        && rounded.compareTo(BigDecimal.TEN.pow(significant)) < 0) {
      int exponent = rounded.precision() - rounded.scale() - 1;
      int fraction = Math.max(0, significant - (exponent + 1));
      return fixed(rounded.setScale(fraction, RoundingMode.HALF_UP), flags, separator, locale);
    }
    return scientific(value, significant - 1, flags, separator);
  }

  /**
   * {@code value} rounded half up to {@code digits} significant digits. TeaVM's {@code
   * BigDecimal.round(MathContext)} returns its value unrounded, so this rounds with {@code
   * setScale}, and again by one place when rounding up gained a digit, as 9.9996 does to four
   * digits.
   */
  static BigDecimal significant(BigDecimal value, int digits) {
    int wholeDigits = value.precision() - value.scale();
    BigDecimal rounded = value.setScale(digits - wholeDigits, RoundingMode.HALF_UP);
    if (rounded.precision() > digits) {
      rounded = rounded.setScale(rounded.scale() - 1, RoundingMode.HALF_UP);
    }
    return rounded;
  }

  private static String fixed(BigDecimal value, int flags, char separator, Locale locale) {
    String plain = value.toPlainString();
    int point = plain.indexOf('.');
    String whole = point < 0 ? plain : plain.substring(0, point);
    String fraction = point < 0 ? "" : plain.substring(point + 1);
    if ((flags & GROUPING_SEPARATOR) != 0) {
      char grouping =
          locale == null ? ',' : new DecimalFormatSymbols(locale).getGroupingSeparator();
      StringBuilder grouped = new StringBuilder();
      for (int i = 0; i < whole.length(); i++) {
        if (i > 0 && (whole.length() - i) % 3 == 0) {
          grouped.append(grouping);
        }
        grouped.append(whole.charAt(i));
      }
      whole = grouped.toString();
    }
    return fraction.isEmpty() ? whole : whole + separator + fraction;
  }

  private static String signed(String body, boolean negative, int flags) {
    if (negative) {
      return (flags & PARENTHESIZED_NEGATIVE) != 0 ? "(" + body + ")" : "-" + body;
    }
    if ((flags & SIGNED) != 0) {
      return "+" + body;
    }
    return (flags & LEADING_SPACE) != 0 ? " " + body : body;
  }

  private static String pad(String text, int flags, int width) {
    if (width <= text.length()) {
      return text;
    }
    StringBuilder spaces = new StringBuilder();
    for (int i = text.length(); i < width; i++) {
      spaces.append(' ');
    }
    return (flags & LEFT_JUSTIFY) != 0 ? text + spaces : spaces + text;
  }

  private static void checkFlags(char conversion, boolean general, int flags, int width) {
    if (!general && (flags & GROUPING_SEPARATOR) != 0) {
      throw new FormatFlagsConversionMismatchException(",", conversion);
    }
    if (general && (flags & ALTERNATE) != 0) {
      throw new FormatFlagsConversionMismatchException("#", conversion);
    }
    if ((flags & SIGNED) != 0 && (flags & LEADING_SPACE) != 0) {
      throw new IllegalFormatFlagsException("+ ");
    }
    if ((flags & ZERO_PADDED) != 0 && (flags & LEFT_JUSTIFY) != 0) {
      throw new IllegalFormatFlagsException("-0");
    }
    if ((flags & (LEFT_JUSTIFY | ZERO_PADDED)) != 0 && width < 0) {
      throw new MissingFormatWidthException("%" + conversion);
    }
  }
}
