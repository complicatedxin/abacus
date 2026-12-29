package com.zincyanide.math.engine;

import com.zincyanide.math.value.CalcValue;

import java.util.List;

/**
 * A registered {@code #name(...)} function. Implementations receive evaluated
 * arguments and the live evaluation context (for arithmetic and settings).
 */
public interface CalcFunction
{
    CalcValue apply(List<CalcValue> args, EvalContext ctx);
}
