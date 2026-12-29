package com.zincyanide.math;

import com.zincyanide.math.arithmetic.Evaluator;
import com.zincyanide.math.engine.CalcFunction;
import com.zincyanide.math.engine.ast.CalcNode;
import com.zincyanide.math.listener.CalcListener;

import java.math.BigDecimal;
import java.util.Map;

/**
 * A parsed expression, immutable and reusable: parse once, evaluate many times
 * with different variables (and optionally different settings). Thread-safe.
 */
public final class CompiledExpression
{
    private final String source;

    private final CalcNode root;

    private final CalcSettings settings;

    private final Map<String, CalcFunction> functions;

    private final CalcListener listener;

    CompiledExpression(String source, CalcNode root, CalcSettings settings,
                       Map<String, CalcFunction> functions, CalcListener listener)
    {
        this.source = source;
        this.root = root;
        this.settings = settings;
        this.functions = functions;
        this.listener = listener;
    }

    public BigDecimal eval()
    {
        return eval(null);
    }

    public BigDecimal eval(Map<String, Number> variables)
    {
        return eval(variables, settings);
    }

    public BigDecimal eval(Map<String, Number> variables, CalcSettings settings)
    {
        Object r = evalValue(variables, settings);
        if (r instanceof BigDecimal)
            return (BigDecimal) r;
        throw new CalcException("expression result is not numeric: " + r);
    }

    public Object evalValue()
    {
        return evalValue(null);
    }

    public Object evalValue(Map<String, Number> variables)
    {
        return evalValue(variables, settings);
    }

    public Object evalValue(Map<String, Number> variables, CalcSettings settings)
    {
        return Evaluator.evaluate(root, variables, settings, functions, listener);
    }

    public String getSource()
    {
        return source;
    }

    @Override
    public String toString()
    {
        return source;
    }
}
