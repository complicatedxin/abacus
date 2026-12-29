package com.zincyanide.math.engine.ast;

import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.CalcValue;

abstract class BinaryNode implements CalcNode
{
    private final int pos;

    final CalcNode left;

    final CalcNode right;

    BinaryNode(int pos, CalcNode left, CalcNode right)
    {
        this.pos = pos;
        this.left = left;
        this.right = right;
    }

    @Override
    public CalcValue eval(EvalContext ctx)
    {
        return apply(ctx, left.eval(ctx), right.eval(ctx));
    }

    abstract CalcValue apply(EvalContext ctx, CalcValue a, CalcValue b);

    @Override
    public int getStartPosition()
    {
        return pos;
    }
}
