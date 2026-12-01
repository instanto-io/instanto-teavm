# Formatter has no %e or %g conversions

**TeaVM version:** 0.17.0, and master as of 2026-11-29 (`736bc31b1`).

**Kind:** a friendly offer of a patch, not a bug report. Proposed text below.

## Draft

> **Would a patch adding `%e`, `%E`, `%g` and `%G` to `TFormatter` be welcome?**
>
> We compile shared Java code with TeaVM, and some of it formats numbers with
> `String.format("%.2e", x)`. It compiles, then throws
> `UnknownFormatConversionException: e` in the browser. We saw in #472 that
> `String.format` support is deliberately partial, and that you suggested
> building on the `java.text` formatters and adding tests, so we would like to
> offer the scientific conversions in that spirit.
>
> We have them working in our own builds and would be glad to turn that into a
> PR against `TFormatter` if it is something you would take. What we have:
>
> - `e`/`E`: `d.ddde±xx` with the precision after the point (default 6) and an
>   exponent of at least two digits.
> - `g`/`G`: the precision as significant digits (default 6, and 1 for 0),
>   fixed notation when the rounded value is at least 10⁻⁴ and below
>   10<sup>precision</sup>, and scientific notation otherwise.
> - The digits of the shortest decimal that reads back as the value, from
>   `Double.toString`/`Float.toString`, rounded half up, as the JDK does.
>   `BigDecimal` arguments too.
> - The flags `- + space 0 ( #` and, for `g`, `,`, with the JDK's checks:
>   `FormatFlagsConversionMismatchException` for `,` with `e` and `#` with `g`,
>   `IllegalFormatFlagsException` for `+ ` and `-0`, and
>   `MissingFormatWidthException` for `-` or `0` without a width.
> - `NaN` and the infinities as the JDK writes them, `0` padding left off them,
>   `null` as `"null"`, and the locale's decimal and grouping separators.
>
> Tests compare 45 results with the strings JDK 21 prints, and check the
> refusals; they pass on JavaScript and Wasm GC and on the JVM.
>
> In a PR the conversions would go into `FormatWriter.formatValue` beside `f`,
> sharing its flag checks. Two things we noticed on the way, which we can
> raise separately if useful:
>
> - `BigDecimal.round(MathContext)` sometimes returns its value unrounded
>   (see the separate report), so our version rounds with `setScale`.
> - `Double.toString` gives subnormal values more digits than the JDK's
>   shortest form, so `%e` of `Double.MIN_VALUE` reads `4.940656e-324` where
>   the JDK prints `4.900000e-324`.

## Where the gap lies

`org.teavm.classlib.java.util.TFormatter.FormatWriter.formatValue(char)` has
cases for `b h s c d o x f %` and throws `UnknownFormatConversionException` for
anything else.

## Our addition

`instanto-teavm-classlib` keeps TeaVM's `formatValue` under another name and
gives it a new body that offers `e`, `E`, `g` and `G` to
`ScientificFormats.write` first and hands every other conversion back. The
tests are in `ScientificFormatTest`.
