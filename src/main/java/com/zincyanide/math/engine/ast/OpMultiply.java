package com.zincyanide.math.engine.ast;

import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.CalcValue;

public final class OpMultiply extends BinaryNode
{
    public OpMultiply(int pos, CalcNode left, CalcNode right)
    {
        super(pos, left, right);
    }

    @Override
    CalcValue apply(EvalContext ctx, CalcValue a, CalcValue b)
    {
        return ctx.arithmetic().multiply(a, b);
    }

    @Override
    public String toString()
    {
        return "(" + left + " * " + right + ")";
    }
}
