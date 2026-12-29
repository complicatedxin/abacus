package com.zincyanide.math.engine.ast;

import com.zincyanide.math.CalcException;
import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.BooleanValue;
import com.zincyanide.math.value.CalcValue;

public final class UnaryNot implements CalcNode
{
    private final int pos;

    private final CalcNode operand;

    public UnaryNot(int pos, CalcNode operand)
    {
        this.pos = pos;
        this.operand = operand;
    }

    @Override
    public CalcValue eval(EvalContext ctx)
    {
        CalcValue v = operand.eval(ctx);
        if (!(v instanceof BooleanValue))
            throw new CalcException("operand of '!' must be boolean");
        return BooleanValue.of(!((BooleanValue) v).getValue());
    }

    @Override
    public int getStartPosition()
    {
        return pos;
    }

    @Override
    public String toString()
    {
        return "!" + operand;
    }
}
