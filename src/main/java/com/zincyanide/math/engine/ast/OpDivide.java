package com.zincyanide.math.engine.ast;

import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.CalcValue;

/**
 * Division. No precision is baked in at parse time — the exact kernel keeps
 * rational results as fractions; inexact results are verified by the Ziv
 * strategy at evaluation time.
 */
public final class OpDivide extends BinaryNode
{
    public OpDivide(int pos, CalcNode left, CalcNode right)
    {
        super(pos, left, right);
    }

    @Override
    CalcValue apply(EvalContext ctx, CalcValue a, CalcValue b)
    {
        return ctx.arithmetic().divide(a, b);
    }

    @Override
    public String toString()
    {
        return "(" + left + " / " + right + ")";
    }
}
