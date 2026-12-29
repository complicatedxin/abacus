package com.zincyanide.math.value;

import com.zincyanide.math.CalcException;

import java.math.BigDecimal;
import java.math.MathContext;

public final class BooleanValue extends CalcValue
{
    public static final BooleanValue TRUE = new BooleanValue(true);

    public static final BooleanValue FALSE = new BooleanValue(false);

    private final boolean value;

    private BooleanValue(boolean value)
    {
        this.value = value;
    }

    public static BooleanValue of(boolean value)
    {
        return value ? TRUE : FALSE;
    }

    public boolean getValue()
    {
        return value;
    }

    @Override
    public BigDecimal toBigDecimal(MathContext mc)
    {
        throw new CalcException("boolean value has no numeric representation");
    }

    @Override
    public boolean isExact()
    {
        return true;
    }

    @Override
    public String toString()
    {
        return Boolean.toString(value);
    }
}
