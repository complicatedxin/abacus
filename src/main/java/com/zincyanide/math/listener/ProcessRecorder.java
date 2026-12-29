package com.zincyanide.math.listener;

import com.zincyanide.math.value.BooleanValue;
import com.zincyanide.math.value.CalcValue;

import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Simple process recorder: collects "left op right = result" steps in
 * evaluation order and renders a report. One instance per evaluation
 * (not thread-safe).
 */
public final class ProcessRecorder implements CalcListener
{
    private static final MathContext DISPLAY = new MathContext(18, RoundingMode.HALF_UP);

    private final List<String> steps = new ArrayList<>();

    @Override
    public void onOperation(String op, CalcValue left, CalcValue right, CalcValue result)
    {
        steps.add(display(left) + " " + op + " " + display(right) + " = " + display(result));
    }

    private static String display(CalcValue v)
    {
        if (v instanceof BooleanValue)
            return v.toString();
        try {
            return v.toBigDecimal(DISPLAY).toPlainString();
        }
        catch (RuntimeException e) {
            return v.toString();
        }
    }

    public List<String> getSteps()
    {
        return Collections.unmodifiableList(steps);
    }

    public void reset()
    {
        steps.clear();
    }

    public String generateProcessReport(String expression, Object result)
    {
        StringBuilder sb = new StringBuilder();
        sb.append("CalcProcess: ").append(expression).append('\n');
        for (String step : steps)
            sb.append("- ").append(step).append('\n');
        sb.append('\n').append(result);
        return sb.toString();
    }
}
