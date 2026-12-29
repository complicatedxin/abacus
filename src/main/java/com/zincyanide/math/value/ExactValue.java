package com.zincyanide.math.value;

import com.zincyanide.math.number.Fraction;

import java.math.BigDecimal;
import java.math.MathContext;

public final class ExactValue extends CalcValue
{
    private final Fraction fraction;

    public ExactValue(Fraction fraction)
    {
        this.fraction = fraction;
    }

    public Fraction getFraction()
    {
        return fraction;
    }

    @Override
    public BigDecimal toBigDecimal(MathContext mc)
    {
        return fraction.toBigDecimal(mc);
    }

    @Override
    public boolean isExact()
    {
        return true;
    }

    @Override
    public String toString()
    {
        return fraction.toString();
    }
}
