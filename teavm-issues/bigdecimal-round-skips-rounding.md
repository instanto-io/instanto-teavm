# BigDecimal.round(MathContext) returns some values unrounded

**TeaVM version:** 0.17.0, and master as of 2026-11-29 (`736bc31b1`).

## Summary

`new BigDecimal("12345.678").round(new MathContext(7, RoundingMode.HALF_UP))`
returns `12345.678`; the JDK returns `12345.68`. Whenever a value has one more
digit than the context's precision, and its bit length makes the precision
estimate one short, `round` leaves it as it is.

## Reproducer

```java
@RunWith(TeaVMTestRunner.class)
public class BigDecimalRoundTest {
    @Test
    public void roundsToTheContextsPrecision() {
        BigDecimal value = new BigDecimal("12345.678");
        assertEquals("12345.68",
                value.round(new MathContext(7, RoundingMode.HALF_UP)).toString());
    }
}
```

## Where the fault lies

`TBigDecimal.inplaceRound(TMathContext)` begins:

```java
if (aproxPrecision() - mcPrecision <= 0 || mcPrecision == 0) {
    return;
}
```

`aproxPrecision()` is documented as `precision()` or `precision() - 1`, and
`round` works on a new `TBigDecimal` whose precision has not been computed, so
the estimate is used. For the unscaled value 12345678 (24 bits) it is
`(int) (23 * log10(2)) + 1 = 7`, one short of 8, so the method returns before
rounding.

## Proposed fix

Return early only when even an estimate one short is below the context's
precision:

```java
if (mcPrecision == 0 || aproxPrecision() < mcPrecision) {
    return;
}
```

The exact `precision()` check that follows already handles values that need
no rounding.

## Our workaround

None in general. `ScientificFormats` in `instanto-teavm-classlib`, which needs
rounding to significant digits, rounds with `setScale` instead.
