package com.zincyanide.math;

import com.zincyanide.math.engine.ParseException;
import com.zincyanide.math.listener.ProcessRecorder;
import org.junit.Assert;
import org.junit.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

/**
 * Expression semantics under the redesigned kernel: exact rational channel,
 * power normalization, Ziv verification, single output rounding.
 */
public class CalculatorTest
{
    private static Map<String, Number> vars()
    {
        Map<String, Number> variables = new HashMap<>();
        variables.put("a", 5);
        variables.put("b", 12);
        variables.put("p", 1_0000);
        variables.put("ir", 0.7);
        return variables;
    }

    // ------------------------------------------------------------------
    // migrated basics
    // ------------------------------------------------------------------

    @Test
    public void expression()
    {
        Assert.assertEquals(new BigDecimal("0.04"), Calculator.calc("4 % 1 ", null));
        Assert.assertEquals(new BigDecimal("0.00"), Calculator.calc("0 / 1", null));
    }

    @Test
    public void variables()
    {
        Assert.assertEquals(new BigDecimal("13.00"),
                Calculator.calc("(#a^2 + #b^2)^0.5", vars()));
        Assert.assertEquals(new BigDecimal("10070.00"),
                Calculator.calc("#p + #p % #ir", vars()));
    }

    @Test
    public void perform()
    {
        Calculator calc = Calculator.builder().build();
        CompiledExpression warm = calc.compile("4 * ((5 + 2) / 3 + 1 )");
        for (int i = 0; i < 500; i++) {
            warm.eval();
        }
        long start = System.nanoTime();
        System.out.println(Calculator.calc("4 * ((5 + 2^3) / 3 + 1 )", null));
        System.out.println("time elapsed: " + (System.nanoTime() - start) + " ns");
        start = System.nanoTime();
        System.out.println(Calculator.calc("4 * ((5 + 2^3.1) / 3 + 1 )", null));
        System.out.println("time elapsed: " + (System.nanoTime() - start) + " ns");
    }

    // ------------------------------------------------------------------
    // exactness: no intermediate rounding error, ever
    // ------------------------------------------------------------------

    @Test
    public void rationalFragmentIsExact()
    {
        Calculator calc = Calculator.builder().scale(4).build();
        // the old running-precision bug: 1/200 @2 -> 0.01 -> *100 = 1.0 (100% error)
        Assert.assertEquals(new BigDecimal("0.5000"), calc.eval("1 / 200 * 100"));
        Assert.assertEquals(new BigDecimal("1.0000"), calc.eval("(1 / 3) * 3"));
        Assert.assertEquals(new BigDecimal("0.3000"), calc.eval("0.1 + 0.2"));
        Assert.assertEquals(new BigDecimal("0.3333"), calc.eval("1 / 3"));
        // order independence
        Assert.assertEquals(calc.eval("1 / 200 * 100"), calc.eval("1 * 100 / 200"));
    }

    @Test
    public void finalScaleIsIndependentOfProcess()
    {
        Assert.assertEquals(new BigDecimal("0.50"),
                Calculator.builder().scale(2).build().eval("1 / 200 * 100"));
        Assert.assertEquals(new BigDecimal("0.500000"),
                Calculator.builder().scale(6).build().eval("1 / 200 * 100"));
    }

    // ------------------------------------------------------------------
    // power normalization: multiplicative cancellation is exact
    // ------------------------------------------------------------------

    @Test
    public void powerNormalization()
    {
        Calculator calc = Calculator.builder().build();
        Assert.assertEquals(new BigDecimal("2.00"), calc.eval("2^0.5 * 2^0.5"));
        Assert.assertEquals(new BigDecimal("4.00"), calc.eval("2^0.5 * 8^0.5"));
        Assert.assertEquals(new BigDecimal("13.00"), calc.eval("169^0.5"));
        Assert.assertEquals(new BigDecimal("5.00"), calc.eval("(5 * 2^0.5) / 2^0.5"));
        Assert.assertEquals(new BigDecimal("-2.00"), calc.eval("(-8)^(1/3)"));
        Assert.assertEquals(new BigDecimal("0.25"), calc.eval("2^(-2)"));
    }

    @Test
    public void exactTieThroughIrrationalCancellation()
    {
        // true value is exactly 0.005 — a HALF_UP tie. Symbolic cancellation
        // makes it an exact rational, so rounding is deterministic (no Ziv oscillation).
        Assert.assertEquals(new BigDecimal("0.01"),
                Calculator.calc("2^0.5 * 2^0.5 / 400", null));
    }

    // ------------------------------------------------------------------
    // irrational fragments: amplification, cancellation, Ziv escalation
    // ------------------------------------------------------------------

    @Test
    public void irrationalAmplification()
    {
        // sqrt(2) * 10^10: intermediate must carry ~12+ digits, not final scale
        Assert.assertEquals(new BigDecimal("14142135623.73"),
                Calculator.calc("2^0.5 * 10^10", null));
    }

    @Test
    public void catastrophicCancellationEscalates()
    {
        // true value ~30.95048801688724; a naive result-magnitude precision
        // estimate gives -3700 here. Ziv escalation must recover 30.95.
        Assert.assertEquals(new BigDecimal("30.95"),
                Calculator.calc("(2^0.5 - 1.41421356237) * 10^13", null));
    }

    @Test
    public void zivCapThrowsInsteadOfSilentWrongValue()
    {
        Calculator calc = Calculator.builder().zivMaxAttempts(1).build();
        try {
            calc.eval("2^0.5");
            Assert.fail("expected CalcException");
        }
        catch (CalcException e) {
            Assert.assertTrue(e.getMessage().contains("undecidable"));
        }
    }

    // ------------------------------------------------------------------
    // rounding modes are honored
    // ------------------------------------------------------------------

    @Test
    public void roundingModes()
    {
        Assert.assertEquals(new BigDecimal("0.01"),
                Calculator.builder().rounding(RoundingMode.HALF_UP).build().eval("0.005"));
        Assert.assertEquals(new BigDecimal("0.00"),
                Calculator.builder().rounding(RoundingMode.HALF_DOWN).build().eval("0.005"));
        Assert.assertEquals(new BigDecimal("0.01"),
                Calculator.builder().rounding(RoundingMode.HALF_UP).build().eval("1 / 200"));
        Assert.assertEquals(new BigDecimal("0.00"),
                Calculator.builder().rounding(RoundingMode.HALF_DOWN).build().eval("1 / 200"));
    }

    // ------------------------------------------------------------------
    // legacy STEP_ROUNDING mode
    // ------------------------------------------------------------------

    @Test
    public void stepRoundingLegacyBehavior()
    {
        // migrated precision test: per-step rounding is now an explicit mode
        Assert.assertEquals(new BigDecimal("0.5000"),
                Calculator.builder().mode(CalcMode.STEP_ROUNDING).runningScale(3).scale(4).build()
                        .eval("1 / 200 * 100"));
        Assert.assertEquals(new BigDecimal("1.0000"),
                Calculator.builder().mode(CalcMode.STEP_ROUNDING).runningScale(2).scale(4).build()
                        .eval("1 / 200 * 100"));
        // rounding mode honored per step (old engine silently dropped it)
        Assert.assertEquals(new BigDecimal("1.0000"),
                Calculator.builder().mode(CalcMode.STEP_ROUNDING).runningScale(2).scale(4)
                        .rounding(RoundingMode.HALF_UP).build().eval("1 / 200 * 100"));
        Assert.assertEquals(new BigDecimal("0.0000"),
                Calculator.builder().mode(CalcMode.STEP_ROUNDING).runningScale(2).scale(4)
                        .rounding(RoundingMode.HALF_DOWN).build().eval("1 / 200 * 100"));
        // migrated basics still hold in legacy mode
        Assert.assertEquals(new BigDecimal("0.04"),
                Calculator.builder().mode(CalcMode.STEP_ROUNDING).build().eval("4 % 1"));
        Assert.assertEquals(new BigDecimal("10070.00"),
                Calculator.builder().mode(CalcMode.STEP_ROUNDING).build().eval("#p + #p % #ir", vars()));
    }

    // ------------------------------------------------------------------
    // functions, conditionals, booleans
    // ------------------------------------------------------------------

    @Test
    public void functions()
    {
        Calculator calc = Calculator.builder().build();
        Assert.assertEquals(new BigDecimal("13.00"), calc.eval("#sqrt(169)"));
        Assert.assertEquals(new BigDecimal("1.41"), calc.eval("#sqrt(2)"));
        Assert.assertEquals(new BigDecimal("3.50"), calc.eval("#abs(-3.5)"));
        Assert.assertEquals(new BigDecimal("3.00"), calc.eval("#min(3, 5)"));
        Assert.assertEquals(new BigDecimal("5.00"), calc.eval("#max(3, 5)"));
        Assert.assertEquals(new BigDecimal("1.23"), calc.eval("#round(1.2345, 2)"));
        Assert.assertEquals(new BigDecimal("1.00"), calc.eval("#mod(10, 3)"));
        Assert.assertEquals(new BigDecimal("-1.00"), calc.eval("#mod(-10, 3)"));
        Assert.assertEquals(new BigDecimal("1024.00"), calc.eval("#pow(2, 10)"));
    }

    @Test
    public void conditionalsAndLogic()
    {
        Calculator calc = Calculator.builder().build();
        Assert.assertEquals(new BigDecimal("20.00"), calc.eval("1 > 2 ? 10 : 20"));
        Map<String, Number> v = new HashMap<>();
        v.put("amount", 2000);
        Assert.assertEquals(new BigDecimal("1800.00"),
                calc.eval("#amount > 1000 ? #amount * 0.9 : #amount", v));
        Assert.assertEquals(new BigDecimal("3.00"), calc.eval("1 > 2 ? 1 : 2 > 3 ? 2 : 3"));
        Assert.assertEquals(Boolean.TRUE, calc.evalValue("1 < 2 and 2 < 3"));
        Assert.assertEquals(Boolean.TRUE, calc.evalValue("1 == 1.0"));
        Assert.assertEquals(Boolean.TRUE, calc.evalValue("true or false"));
        Assert.assertEquals(Boolean.TRUE, calc.evalValue("!false"));
        Assert.assertEquals(Boolean.FALSE, calc.evalValue("2 <= 1"));
        // short-circuit: right branch would throw if evaluated
        Assert.assertEquals(new BigDecimal("1.00"), calc.eval("true ? 1 : 1/0"));
    }

    @Test
    public void booleanPassthroughAndNumericContract()
    {
        Calculator calc = Calculator.builder().build();
        Assert.assertEquals(Boolean.TRUE, calc.evalValue("2 > 1"));
        try {
            calc.eval("2 > 1");
            Assert.fail("expected CalcException");
        }
        catch (CalcException e) {
            Assert.assertTrue(e.getMessage().contains("not numeric"));
        }
    }

    // ------------------------------------------------------------------
    // compile once, evaluate many
    // ------------------------------------------------------------------

    @Test
    public void compiledExpressionReuse()
    {
        Calculator calc = Calculator.builder().build();
        CompiledExpression e = calc.compile("#p + #p % #ir");
        Assert.assertEquals(new BigDecimal("10070.00"), e.eval(vars()));
        Map<String, Number> other = new HashMap<>();
        other.put("p", 200);
        other.put("ir", 1.5);
        Assert.assertEquals(new BigDecimal("203.00"), e.eval(other));
        // same AST, different output settings
        Assert.assertEquals(new BigDecimal("10070.0000"),
                e.eval(vars(), Calculator.builder().scale(4).build().getSettings()));
    }

    // ------------------------------------------------------------------
    // errors
    // ------------------------------------------------------------------

    @Test
    public void errorCases()
    {
        Calculator calc = Calculator.builder().build();
        assertCalcThrows(calc, "1 / 0");
        assertCalcThrows(calc, "#missing + 1");
        assertCalcThrows(calc, "#nope(1)");
        assertCalcThrows(calc, "2^#sqrt(2)");          // irrational exponent
        assertCalcThrows(calc, "(-2)^0.5");            // even root of negative
        assertCalcThrows(calc, "0^(-1)");
        assertCalcThrows(calc, "true + 1");
        assertParseThrows("1 +");
        assertParseThrows("");
        assertParseThrows("2^3^2");                    // SpEL: '^' is non-chaining
        assertParseThrows("1 < 2 < 3");                // relational non-chaining
        assertParseThrows("T(java.lang.Runtime)");     // type references removed
        assertParseThrows("new java.io.File('x')");    // constructors removed
        assertParseThrows("'abc'");                    // strings removed
        assertParseThrows("1 = 2");                    // assignment removed
        assertParseThrows("3.");
    }

    private static void assertCalcThrows(Calculator calc, String expr)
    {
        try {
            calc.eval(expr);
            Assert.fail("expected CalcException for: " + expr);
        }
        catch (CalcException expected) {
            // ok
        }
    }

    private static void assertParseThrows(String expr)
    {
        try {
            Calculator.builder().build().compile(expr);
            Assert.fail("expected ParseException for: " + expr);
        }
        catch (ParseException expected) {
            // ok
        }
    }

    // ------------------------------------------------------------------
    // process recording
    // ------------------------------------------------------------------

    @Test
    public void processRecording()
    {
        ProcessRecorder recorder = new ProcessRecorder();
        Calculator calc = Calculator.builder().listener(recorder).build();
        BigDecimal r = calc.eval("(1 + 2) * 3");
        Assert.assertEquals(new BigDecimal("9.00"), r);
        Assert.assertEquals(2, recorder.getSteps().size());
        Assert.assertEquals("1 + 2 = 3", recorder.getSteps().get(0));
        Assert.assertEquals("3 * 3 = 9", recorder.getSteps().get(1));
        String report = recorder.generateProcessReport("(1 + 2) * 3", r);
        Assert.assertTrue(report.contains("CalcProcess"));
        Assert.assertTrue(report.contains("9.00"));
    }

    @Test
    public void processRecordingUsesFinalPassOnly()
    {
        ProcessRecorder recorder = new ProcessRecorder();
        Calculator calc = Calculator.builder().listener(recorder).build();
        // irrational result -> multiple Ziv passes; recorder must not duplicate steps
        // one pass records: 2^0.5, 10^10, and the multiplication = 3 operations
        calc.eval("2^0.5 * 10^10");
        Assert.assertEquals(3, recorder.getSteps().size());
    }

    // ------------------------------------------------------------------
    // README examples (smoke)
    // ------------------------------------------------------------------

    @Test
    public void readmeExamples()
    {
        Assert.assertEquals(new BigDecimal("0.04"), Calculator.calc("4 % 1 ", null));
        Assert.assertEquals(new BigDecimal("0.00"), Calculator.calc("0 / 1", null));
        Assert.assertEquals(new BigDecimal("13.00"), Calculator.calc("(#a^2 + #b^2)^0.5", vars()));
        Assert.assertEquals(new BigDecimal("10070.00"), Calculator.calc("#p + #p % #ir", vars()));
        Assert.assertEquals(new BigDecimal("0.5000"),
                Calculator.builder().scale(4).build().eval("1 / 200 * 100"));
    }
}
