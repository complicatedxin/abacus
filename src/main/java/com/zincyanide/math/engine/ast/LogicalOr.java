package com.zincyanide.math.engine.ast;

import com.zincyanide.math.CalcException;
import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.BooleanValue;
import com.zincyanide.math.value.CalcValue;

/** Short-circuiting logical OR ({@code or} / {@code ||}). */
public final class LogicalOr extends BinaryNode
{
    public LogicalOr(int pos, CalcNode left, CalcNode right)
    {
        super(pos, left, right);
    }

    @Override
    CalcValue apply(EvalContext ctx, CalcValue a, CalcValue b)
    {
        // not used: short-circuit requires lazy right operand
        throw new UnsupportedOperationException();
    }

    @Override
    public CalcValue eval(EvalContext ctx)
    {
        CalcValue a = left.eval(ctx);
        if (!(a instanceof BooleanValue))
            throw new CalcException("operand of 'or' must be boolean");
        if (((BooleanValue) a).getValue())
            return BooleanValue.TRUE;
        CalcValue b = right.eval(ctx);
        if (!(b instanceof BooleanValue))
            throw new CalcException("operand of 'or' must be boolean");
        return BooleanValue.of(((BooleanValue) b).getValue());
    }

    @Override
    public String toString()
    {
        return "(" + left + " or " + right + ")";
    }
}
