package com.zincyanide.math.engine.ast;

import com.zincyanide.math.CalcException;
import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.BooleanValue;
import com.zincyanide.math.value.CalcValue;

public final class UnaryPlus implements CalcNode
{
    private final int pos;

    private final CalcNode operand;

    public UnaryPlus(int pos, CalcNode operand)
    {
        this.pos = pos;
        this.operand = operand;
    }

    @Override
    public CalcValue eval(EvalContext ctx)
    {
        CalcValue v = operand.eval(ctx);
        if (v instanceof BooleanValue)
            throw new CalcException("boolean operand in unary '+'");
        return v;
    }

    @Override
    public int getStartPosition()
    {
        return pos;
    }

    @Override
    public String toString()
    {
        return "+" + operand;
    }
}
