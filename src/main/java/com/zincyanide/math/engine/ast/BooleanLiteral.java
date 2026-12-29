package com.zincyanide.math.engine.ast;

import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.BooleanValue;
import com.zincyanide.math.value.CalcValue;

public final class BooleanLiteral implements CalcNode
{
    private final int pos;

    private final boolean value;

    public BooleanLiteral(int pos, boolean value)
    {
        this.pos = pos;
        this.value = value;
    }

    @Override
    public CalcValue eval(EvalContext ctx)
    {
        return BooleanValue.of(value);
    }

    @Override
    public int getStartPosition()
    {
        return pos;
    }

    @Override
    public String toString()
    {
        return Boolean.toString(value);
    }
}
