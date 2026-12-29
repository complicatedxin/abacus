package com.zincyanide.math.engine.ast;

import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.CalcValue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** {@code #name(args...)} function call, resolved from the context registry. */
public final class FunctionReference implements CalcNode
{
    private final int pos;

    private final String name;

    private final List<CalcNode> args;

    public FunctionReference(int pos, String name, List<CalcNode> args)
    {
        this.pos = pos;
        this.name = name;
        this.args = Collections.unmodifiableList(new ArrayList<>(args));
    }

    @Override
    public CalcValue eval(EvalContext ctx)
    {
        List<CalcValue> values = new ArrayList<>(args.size());
        for (CalcNode arg : args)
            values.add(arg.eval(ctx));
        return ctx.callFunction(name, values);
    }

    @Override
    public int getStartPosition()
    {
        return pos;
    }

    @Override
    public String toString()
    {
        return "#" + name + "(...)";
    }
}
