package com.zincyanide.math.function;

import com.zincyanide.math.CalcException;
import com.zincyanide.math.engine.CalcFunction;
import com.zincyanide.math.number.Fraction;
import com.zincyanide.math.value.CalcValue;
import com.zincyanide.math.value.ExactValue;
import com.zincyanide.math.value.NumericValue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Built-in functions, registered in the evaluation context:
 * {@code #sqrt #abs #min #max #round(x, scale) #mod(a, b) #pow(a, b)}.
 *
 * <p>sqrt is x^(1/2) through the symbolic power channel (perfect squares
 * collapse to exact rationals); abs/min/max preserve symbolic operands;
 * round is an explicit numeric function; mod is true truncated-division
 * remainder (the '%' operator means percentage).
 */
public final class Functions
{
    private Functions() {   }

    public static Map<String, CalcFunction> defaults()
    {
        Map<String, CalcFunction> m = new HashMap<>();
        m.put("sqrt", (args, ctx) -> {
            arity(args, 1, "sqrt");
            return ctx.arithmetic().pow(args.get(0), new ExactValue(Fraction.HALF));
        });
        m.put("abs", (args, ctx) -> {
            arity(args, 1, "abs");
            return ctx.arithmetic().abs(args.get(0));
        });
        m.put("min", (args, ctx) -> {
            arity(args, 2, "min");
            return ctx.arithmetic().compare(args.get(0), args.get(1)) <= 0 ? args.get(0) : args.get(1);
        });
        m.put("max", (args, ctx) -> {
            arity(args, 2, "max");
            return ctx.arithmetic().compare(args.get(0), args.get(1)) >= 0 ? args.get(0) : args.get(1);
        });
        m.put("round", (args, ctx) -> {
            arity(args, 2, "round");
            if (!(args.get(1) instanceof ExactValue) || !((ExactValue) args.get(1)).getFraction().isInteger())
                throw new CalcException("#round scale must be an integer");
            int scale = ((ExactValue) args.get(1)).getFraction().intValueExact();
            if (scale < 0)
                throw new CalcException("#round scale must be >= 0");
            return new NumericValue(args.get(0).toBigDecimal(ctx.arithmetic().getMathContext())
                    .setScale(scale, ctx.arithmetic().getSettings().getRounding()));
        });
        m.put("mod", (args, ctx) -> {
            arity(args, 2, "mod");
            return ctx.arithmetic().remainder(args.get(0), args.get(1));
        });
        m.put("pow", (args, ctx) -> {
            arity(args, 2, "pow");
            return ctx.arithmetic().pow(args.get(0), args.get(1));
        });
        return m;
    }

    private static void arity(List<CalcValue> args, int n, String name)
    {
        if (args.size() != n)
            throw new CalcException("#" + name + " expects " + n + " argument(s), got " + args.size());
    }
}
