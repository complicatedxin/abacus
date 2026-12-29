package com.zincyanide.math.engine.ast;

import com.zincyanide.math.CalcException;
import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.BooleanValue;
import com.zincyanide.math.value.CalcValue;

/** {@code cond ? ifTrue : ifFalse}, only the taken branch is evaluated. */
public final class Ternary implements CalcNode
{
    private final int pos;

    private final CalcNode condition;

    private final CalcNode ifTrue;

    private final CalcNode ifFalse;

    public Ternary(int pos, CalcNode condition, CalcNode ifTrue, CalcNode ifFalse)
    {
        this.pos = pos;
        this.condition = condition;
        this.ifTrue = ifTrue;
        this.ifFalse = ifFalse;
    }

    @Override
    public CalcValue eval(EvalContext ctx)
    {
        CalcValue c = condition.eval(ctx);
        if (!(c instanceof BooleanValue))
            throw new CalcException("ternary condition must be boolean");
        return ((BooleanValue) c).getValue() ? ifTrue.eval(ctx) : ifFalse.eval(ctx);
    }

    @Override
    public int getStartPosition()
    {
        return pos;
    }

    @Override
    public String toString()
    {
        return "(" + condition + " ? " + ifTrue + " : " + ifFalse + ")";
    }
}
