package com.zincyanide.math.engine.ast;

import com.zincyanide.math.CalcException;
import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.CalcValue;

/** {@code #name} variable reference. */
public final class VariableReference implements CalcNode
{
    private final int pos;

    private final String name;

    public VariableReference(int pos, String name)
    {
        this.pos = pos;
        this.name = name;
    }

    @Override
    public CalcValue eval(EvalContext ctx)
    {
        CalcValue v = ctx.getVariable(name);
        if (v == null)
            throw new CalcException("unknown variable '#" + name + "'");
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
        return "#" + name;
    }
}
