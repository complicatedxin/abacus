package com.zincyanide.math.engine.ast;

import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.CalcValue;

/** Percentage: {@code a % b = a * b / 100}. True modulo is {@code #mod(a, b)}. */
public final class OpMod extends BinaryNode
{
    public OpMod(int pos, CalcNode left, CalcNode right)
    {
        super(pos, left, right);
    }

    @Override
    CalcValue apply(EvalContext ctx, CalcValue a, CalcValue b)
    {
        return ctx.arithmetic().percent(a, b);
    }

    @Override
    public String toString()
    {
        return "(" + left + " % " + right + ")";
    }
}
