package com.zincyanide.math.arithmetic;

import com.zincyanide.math.CalcException;
import com.zincyanide.math.CalcMode;
import com.zincyanide.math.CalcSettings;
import com.zincyanide.math.engine.CalcFunction;
import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.engine.ast.CalcNode;
import com.zincyanide.math.listener.CalcListener;
import com.zincyanide.math.number.Fraction;
import com.zincyanide.math.value.BooleanValue;
import com.zincyanide.math.value.CalcValue;
import com.zincyanide.math.value.ExactValue;
import com.zincyanide.math.value.NumericValue;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Evaluation orchestrator.
 *
 * <p>EXACT mode: evaluate once at working precision D = finalScale + 18.
 * If the result is an exact rational, round once — provably correct, no
 * verification needed. Otherwise apply the Ziv strategy: re-evaluate at
 * D + 16, compare the rounded outputs, escalate until two consecutive
 * passes agree. Escalation is capped; on cap the evaluator throws rather
 * than silently returning a possibly wrong value.
 *
 * <p>STEP_ROUNDING mode: single pass, per-operation rounding, no Ziv.
 *
 * <p>Listener events are buffered per pass and only the successful pass is
 * replayed, so process recording matches the returned precision.
 */
public final class Evaluator
{
    private static final int ZIV_INITIAL_GUARD = 18;

    private static final int ZIV_STEP = 16;

    private Evaluator() {   }

    public static Object evaluate(CalcNode root, Map<String, Number> variables, CalcSettings settings,
                                  Map<String, CalcFunction> functions, CalcListener listener)
    {
        Map<String, CalcValue> vars = convertVariables(variables, settings);

        if (settings.getMode() == CalcMode.STEP_ROUNDING) {
            MathContext mc = new MathContext(settings.getRunningScale() + 12, settings.getRounding());
            Arithmetic arithmetic = new Arithmetic(settings, mc, listener);
            CalcValue v = root.eval(new EvalContext(vars, functions, arithmetic));
            return finish(v, settings, mc);
        }

        int digits = settings.getFinalScale() + ZIV_INITIAL_GUARD;
        BigDecimal prev = null;
        for (int attempt = 1; attempt <= settings.getZivMaxAttempts(); attempt++) {
            if (attempt > 1 && digits > settings.getZivMaxDigits())
                break;
            MathContext mc = new MathContext(digits, settings.getRounding());
            OpBuffer buffer = listener == null ? null : new OpBuffer();
            Arithmetic arithmetic = new Arithmetic(settings, mc, buffer);
            CalcValue v = root.eval(new EvalContext(vars, functions, arithmetic));

            if (v instanceof BooleanValue) {
                replay(buffer, listener);
                return ((BooleanValue) v).getValue();
            }
            if (v instanceof ExactValue) {
                replay(buffer, listener);
                return ((ExactValue) v).getFraction()
                        .toBigDecimal(settings.getFinalScale(), settings.getRounding());
            }
            BigDecimal r = v.toBigDecimal(new MathContext(digits + 6, settings.getRounding()))
                    .setScale(settings.getFinalScale(), settings.getRounding());
            if (prev != null && prev.equals(r)) {
                replay(buffer, listener);
                return r;
            }
            prev = r;
            digits += ZIV_STEP;
        }
        throw new CalcException("rounding undecidable: result did not stabilize after "
                + settings.getZivMaxAttempts() + " evaluations (working precision cap "
                + settings.getZivMaxDigits() + " digits)");
    }

    private static Object finish(CalcValue v, CalcSettings settings, MathContext mc)
    {
        if (v instanceof BooleanValue)
            return ((BooleanValue) v).getValue();
        if (v instanceof ExactValue)
            return ((ExactValue) v).getFraction().toBigDecimal(settings.getFinalScale(), settings.getRounding());
        return v.toBigDecimal(mc).setScale(settings.getFinalScale(), settings.getRounding());
    }

    private static Map<String, CalcValue> convertVariables(Map<String, Number> variables, CalcSettings settings)
    {
        Map<String, CalcValue> out = new HashMap<>();
        if (variables != null) {
            for (Map.Entry<String, Number> e : variables.entrySet()) {
                Number n = e.getValue();
                if (n == null)
                    throw new CalcException("variable '" + e.getKey() + "' is null");
                if (settings.getMode() == CalcMode.STEP_ROUNDING)
                    out.put(e.getKey(), new NumericValue(new BigDecimal(n.toString())));
                else
                    out.put(e.getKey(), new ExactValue(Fraction.fromNumber(n)));
            }
        }
        return out;
    }

    private static void replay(OpBuffer buffer, CalcListener listener)
    {
        if (buffer != null && listener != null) {
            for (Object[] op : buffer.ops)
                listener.onOperation((String) op[0], (CalcValue) op[1], (CalcValue) op[2], (CalcValue) op[3]);
        }
    }

    private static final class OpBuffer implements CalcListener
    {
        final List<Object[]> ops = new ArrayList<>();

        @Override
        public void onOperation(String op, CalcValue left, CalcValue right, CalcValue result)
        {
            ops.add(new Object[]{op, left, right, result});
        }
    }
}
