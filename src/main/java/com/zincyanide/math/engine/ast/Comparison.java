package com.zincyanide.math.engine.ast;

import com.zincyanide.math.CalcException;
import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.BooleanValue;
import com.zincyanide.math.value.CalcValue;

public final class Comparison extends BinaryNode
{
    public enum Op
    {
        LT, LE, GT, GE, EQ, NE
    }

    private final Op op;

    public Comparison(int pos, Op op, CalcNode left, CalcNode right)
    {
        super(pos, left, right);
        this.op = op;
    }

    @Override
    CalcValue apply(EvalContext ctx, CalcValue a, CalcValue b)
    {
        boolean aBool = a instanceof BooleanValue;
        boolean bBool = b instanceof BooleanValue;
        if (aBool || bBool) {
            if (op == Op.EQ)
                return BooleanValue.of(aBool && bBool
                        && ((BooleanValue) a).getValue() == ((BooleanValue) b).getValue());
            if (op == Op.NE)
                return BooleanValue.of(!(aBool && bBool
                        && ((BooleanValue) a).getValue() == ((BooleanValue) b).getValue()));
            throw new CalcException("cannot order boolean against numeric");
        }
        int c = ctx.arithmetic().compare(a, b);
        switch (op) {
            case LT: return BooleanValue.of(c < 0);
            case LE: return BooleanValue.of(c <= 0);
            case GT: return BooleanValue.of(c > 0);
            case GE: return BooleanValue.of(c >= 0);
            case EQ: return BooleanValue.of(c == 0);
            case NE: return BooleanValue.of(c != 0);
            default: throw new IllegalStateException(op.toString());
        }
    }

    @Override
    public String toString()
    {
        return "(" + left + " " + op + " " + right + ")";
    }
}
