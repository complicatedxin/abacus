package com.zincyanide.math.op;

import com.zincyanide.math.CalcSettings;
import com.zincyanide.math.arithmetic.Arithmetic;
import com.zincyanide.math.number.Fraction;
import com.zincyanide.math.value.CalcValue;
import com.zincyanide.math.value.ExactValue;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Plain-number facade over the exact kernel. Inputs are any {@link Number};
 * they are converted exactly via their string representation (never through
 * binary floating point arithmetic).
 *
 * <p>add/subtract/multiply return the exact result (inputs are decimal
 * representations, so results terminate). divide takes an explicit scale and
 * rounding mode — the rounding mode is honored.
 */
public class Abacus
{
    private static final MathContext EXACT = MathContext.UNLIMITED;

    private static final MathContext WORK = new MathContext(34, RoundingMode.HALF_UP);

    public static BigDecimal add(Number n1, Number n2)
    {
        return Fraction.fromNumber(n1).add(Fraction.fromNumber(n2)).toBigDecimal(EXACT);
    }

    public static BigDecimal subtract(Number n1, Number n2)
    {
        return Fraction.fromNumber(n1).subtract(Fraction.fromNumber(n2)).toBigDecimal(EXACT);
    }

    public static BigDecimal multiply(Number n1, Number n2)
    {
        return Fraction.fromNumber(n1).multiply(Fraction.fromNumber(n2)).toBigDecimal(EXACT);
    }

    public static BigDecimal divide(Number n1, Number n2)
    {
        return divide(n1, n2, CalcSettings.DEFAULT_FINAL_SCALE, CalcSettings.DEFAULT_ROUNDING);
    }

    public static BigDecimal divide(Number n1, Number n2, int fractionScale)
    {
        return divide(n1, n2, fractionScale, CalcSettings.DEFAULT_ROUNDING);
    }

    public static BigDecimal divide(Number n1, Number n2, int fractionScale, RoundingMode mode)
    {
        return Fraction.fromNumber(n1).divide(Fraction.fromNumber(n2)).toBigDecimal(fractionScale, mode);
    }

    public static BigDecimal pow(Number n1, Integer n2)
    {
        return Fraction.fromNumber(n1).pow(Objects.requireNonNull(n2)).toBigDecimal(EXACT);
    }

    /**
     * Fractional power through the kernel: the exponent is taken exactly from
     * its string form (0.5 → 1/2), perfect powers collapse to exact results,
     * other roots are evaluated at 34 significant digits.
     */
    public static BigDecimal pow(Number n1, Double n2)
    {
        Fraction e = Fraction.parse(Objects.requireNonNull(n2).toString());
        Arithmetic arithmetic = new Arithmetic(CalcSettings.defaults(), WORK, null);
        CalcValue r = arithmetic.pow(new ExactValue(Fraction.fromNumber(n1)), new ExactValue(e));
        return r.toBigDecimal(WORK);
    }
}
