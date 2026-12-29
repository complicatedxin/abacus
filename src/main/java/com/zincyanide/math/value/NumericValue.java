package com.zincyanide.math.value;

import java.math.BigDecimal;
import java.math.MathContext;

/**
 * BigDecimal at the working precision. Produced when symbolic forms cannot be
 * maintained (addition of unlike power terms, #round, denominator safety valve)
 * and by every operation in STEP_ROUNDING mode. Final rounding of these values
 * is verified by the Ziv double-evaluation strategy.
 */
public final class NumericValue extends CalcValue
{
    private final BigDecimal value;

    public NumericValue(BigDecimal value)
    {
        this.value = value;
    }

    public BigDecimal getValue()
    {
        return value;
    }

    @Override
    public BigDecimal toBigDecimal(MathContext mc)
    {
        return value.round(mc);
    }

    @Override
    public boolean isExact()
    {
        return false;
    }

    @Override
    public String toString()
    {
        return value.toString();
    }
}
