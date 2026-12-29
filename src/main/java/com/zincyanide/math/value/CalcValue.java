package com.zincyanide.math.value;

import java.math.BigDecimal;
import java.math.MathContext;

/**
 * A value in the calculation kernel. Three numeric states plus boolean:
 * <ul>
 *   <li>{@link ExactValue} — rational, BigInteger fraction, zero error;</li>
 *   <li>{@link PowerValue} — rational coefficient × ∏ base^rational exponent
 *       (normalized power product), zero error, collapses to ExactValue when
 *       all exponents become integers;</li>
 *   <li>{@link NumericValue} — BigDecimal at the working precision, used when
 *       symbolic forms cannot be maintained (addition of unlike power terms,
 *       explicit numeric functions);</li>
 *   <li>{@link BooleanValue} — comparison / logical results, passed through
 *       to the caller unrounded.</li>
 * </ul>
 */
public abstract class CalcValue
{
    /**
     * Numeric view at the given working precision. Exact values convert with
     * a single correctly-rounded division; power products evaluate their
     * irrational factors at the working precision (plus internal guard digits).
     */
    public abstract BigDecimal toBigDecimal(MathContext mc);

    /** True if this value carries no numerical error (Exact, Power, Boolean). */
    public abstract boolean isExact();
}
