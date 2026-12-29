package com.zincyanide.math;

import com.zincyanide.math.engine.CalcFunction;
import com.zincyanide.math.engine.ExpressionParser;
import com.zincyanide.math.function.Functions;
import com.zincyanide.math.listener.CalcListener;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Expression calculator. Immutable and thread-safe; build once, reuse.
 *
 * <pre>{@code
 * Calculator calc = Calculator.builder()
 *         .scale(2)
 *         .rounding(RoundingMode.HALF_UP)
 *         .build();
 * BigDecimal r = calc.eval("1/200*100");                  // 0.50 (exact)
 * CompiledExpression e = calc.compile("#p + #p % #ir");   // parse once
 * BigDecimal r2 = e.eval(variables);                      // evaluate many times
 * }</pre>
 *
 * <p>Default mode {@link CalcMode#EXACT}: rational fragments are computed
 * exactly (BigInteger fractions), irrational fragments are symbolically
 * normalized and verified by double evaluation; rounding happens once, at
 * the output, with the configured {@link RoundingMode}.
 */
public final class Calculator
{
    private final CalcSettings settings;

    private final Map<String, CalcFunction> functions;

    private final CalcListener listener;

    private Calculator(CalcSettings settings, Map<String, CalcFunction> functions, CalcListener listener)
    {
        this.settings = settings;
        this.functions = functions;
        this.listener = listener;
    }

    public static Builder builder()
    {
        return new Builder();
    }

    /** Convenience entry with default settings (EXACT, scale 2, HALF_UP). */
    public static BigDecimal calc(String expression, Map<String, Number> variables)
    {
        return builder().build().eval(expression, variables);
    }

    public BigDecimal eval(String expression)
    {
        return eval(expression, null);
    }

    public BigDecimal eval(String expression, Map<String, Number> variables)
    {
        return compile(expression).eval(variables);
    }

    public Object evalValue(String expression)
    {
        return evalValue(expression, null);
    }

    public Object evalValue(String expression, Map<String, Number> variables)
    {
        return compile(expression).evalValue(variables);
    }

    public CompiledExpression compile(String expression)
    {
        // a fresh parser per call: the parser carries mutable token-stream state
        return new CompiledExpression(expression, new ExpressionParser().parse(expression),
                settings, functions, listener);
    }

    public CalcSettings getSettings()
    {
        return settings;
    }

    public static final class Builder
    {
        private int scale = CalcSettings.DEFAULT_FINAL_SCALE;

        private RoundingMode rounding = CalcSettings.DEFAULT_ROUNDING;

        private CalcMode mode = CalcMode.EXACT;

        private int runningScale = CalcSettings.DEFAULT_RUNNING_SCALE;

        private int zivMaxAttempts = CalcSettings.DEFAULT_ZIV_MAX_ATTEMPTS;

        private int zivMaxDigits = CalcSettings.DEFAULT_ZIV_MAX_DIGITS;

        private CalcListener listener;

        private final Map<String, CalcFunction> functions = Functions.defaults();

        /** Final output decimal places (default 2). */
        public Builder scale(int scale)
        {
            this.scale = scale;
            return this;
        }

        /** Output rounding mode (default HALF_UP); honored everywhere, including STEP_ROUNDING. */
        public Builder rounding(RoundingMode rounding)
        {
            if (rounding == null)
                throw new IllegalArgumentException("rounding must not be null");
            this.rounding = rounding;
            return this;
        }

        public Builder mode(CalcMode mode)
        {
            if (mode == null)
                throw new IllegalArgumentException("mode must not be null");
            this.mode = mode;
            return this;
        }

        /** Per-operation scale for STEP_ROUNDING mode (default 6). */
        public Builder runningScale(int runningScale)
        {
            this.runningScale = runningScale;
            return this;
        }

        /** Max Ziv evaluation passes before throwing "rounding undecidable" (default 5). */
        public Builder zivMaxAttempts(int zivMaxAttempts)
        {
            this.zivMaxAttempts = zivMaxAttempts;
            return this;
        }

        /** Max Ziv working precision in significant digits (default 200). */
        public Builder zivMaxDigits(int zivMaxDigits)
        {
            this.zivMaxDigits = zivMaxDigits;
            return this;
        }

        public Builder listener(CalcListener listener)
        {
            this.listener = listener;
            return this;
        }

        /** Register or override a {@code #name(...)} function. */
        public Builder function(String name, CalcFunction function)
        {
            this.functions.put(name, function);
            return this;
        }

        public Calculator build()
        {
            CalcSettings settings = new CalcSettings(mode, scale, rounding, runningScale, zivMaxAttempts, zivMaxDigits);
            return new Calculator(settings, Collections.unmodifiableMap(new HashMap<>(functions)), listener);
        }
    }
}
