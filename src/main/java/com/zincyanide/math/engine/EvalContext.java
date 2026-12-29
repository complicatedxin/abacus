package com.zincyanide.math.engine;

import com.zincyanide.math.CalcException;
import com.zincyanide.math.arithmetic.Arithmetic;
import com.zincyanide.math.value.CalcValue;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Per-evaluation context: variables, function registry and the arithmetic
 * kernel bound to the current working precision. All precision/settings live
 * here (evaluation time), never in the AST (parse time).
 */
public final class EvalContext
{
    private final Map<String, CalcValue> variables;

    private final Map<String, CalcFunction> functions;

    private final Arithmetic arithmetic;

    public EvalContext(Map<String, CalcValue> variables, Map<String, CalcFunction> functions, Arithmetic arithmetic)
    {
        this.variables = variables == null ? Collections.<String, CalcValue>emptyMap() : variables;
        this.functions = functions == null ? Collections.<String, CalcFunction>emptyMap() : functions;
        this.arithmetic = arithmetic;
    }

    public CalcValue getVariable(String name)
    {
        return variables.get(name);
    }

    public CalcValue callFunction(String name, List<CalcValue> args)
    {
        CalcFunction f = functions.get(name);
        if (f == null)
            throw new CalcException("unknown function '#" + name + "'");
        return f.apply(args, this);
    }

    public Arithmetic arithmetic()
    {
        return arithmetic;
    }
}
