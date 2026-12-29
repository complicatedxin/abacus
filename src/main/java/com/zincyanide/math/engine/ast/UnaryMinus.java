package com.zincyanide.math.engine.ast;

import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.CalcValue;

public final class UnaryMinus implements CalcNode
{
    private final int pos;

    private final CalcNode operand;

    public UnaryMinus(int pos, CalcNode operand)
    {
        this.pos = pos;
        this.operand = operand;
    }

    @Override
    public CalcValue eval(EvalContext ctx)
    {
        return ctx.arithmetic().negate(operand.eval(ctx));
    }

    @Override
    public int getStartPosition()
    {
        return pos;
    }

    @Override
    public String toString()
    {
        return "-" + operand;
    }
}
