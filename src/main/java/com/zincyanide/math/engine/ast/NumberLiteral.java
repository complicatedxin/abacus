package com.zincyanide.math.engine.ast;

import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.number.Fraction;
import com.zincyanide.math.value.CalcValue;
import com.zincyanide.math.value.ExactValue;

/**
 * Numeric literal, parsed exactly from its token string at parse time
 * (never through double).
 */
public final class NumberLiteral implements CalcNode
{
    private final int pos;

    private final Fraction value;

    private final String text;

    public NumberLiteral(int pos, Fraction value, String text)
    {
        this.pos = pos;
        this.value = value;
        this.text = text;
    }

    @Override
    public CalcValue eval(EvalContext ctx)
    {
        return new ExactValue(value);
    }

    @Override
    public int getStartPosition()
    {
        return pos;
    }

    @Override
    public String toString()
    {
        return text;
    }
}
