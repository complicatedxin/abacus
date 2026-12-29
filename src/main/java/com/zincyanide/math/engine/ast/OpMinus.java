package com.zincyanide.math.engine.ast;

import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.CalcValue;

public final class OpMinus extends BinaryNode
{
    public OpMinus(int pos, CalcNode left, CalcNode right)
    {
        super(pos, left, right);
    }

    @Override
    CalcValue apply(EvalContext ctx, CalcValue a, CalcValue b)
    {
        return ctx.arithmetic().subtract(a, b);
    }

    @Override
    public String toString()
    {
        return "(" + left + " - " + right + ")";
    }
}
