package com.zincyanide.math.arithmetic;

import com.zincyanide.math.CalcException;
import com.zincyanide.math.CalcMode;
import com.zincyanide.math.CalcSettings;
import com.zincyanide.math.listener.CalcListener;
import com.zincyanide.math.number.Fraction;
import com.zincyanide.math.value.BooleanValue;
import com.zincyanide.math.value.CalcValue;
import com.zincyanide.math.value.ExactValue;
import com.zincyanide.math.value.NumericValue;
import com.zincyanide.math.value.PowerValue;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Map;
import java.util.TreeMap;

/**
 * The arithmetic kernel. One instance per evaluation pass, bound to a working
 * MathContext (significant digits — relative precision) and the settings.
 *
 * <p>EXACT mode dispatch: rational operands stay in the exact fraction channel;
 * power products merge symbolically; only unlike-term addition, explicit
 * numeric functions and the denominator safety valve demote to BigDecimal.
 * STEP_ROUNDING mode performs plain BigDecimal arithmetic rounded after every
 * operation (legacy compliance behavior).
 */
public final class Arithmetic
{
    private static final int MAX_FRACTION_BITS = 4096;

    private static final Fraction HUNDRED = Fraction.HUNDRED;

    private final CalcSettings settings;

    private final MathContext mc;

    private final CalcListener listener;

    private final boolean step;

    public Arithmetic(CalcSettings settings, MathContext mc, CalcListener listener)
    {
        this.settings = settings;
        this.mc = mc;
        this.listener = listener;
        this.step = settings.getMode() == CalcMode.STEP_ROUNDING;
    }

    public CalcSettings getSettings()
    {
        return settings;
    }

    public MathContext getMathContext()
    {
        return mc;
    }

    // ------------------------------------------------------------------
    // binary operations
    // ------------------------------------------------------------------

    public CalcValue add(CalcValue a, CalcValue b)
    {
        requireNumeric(a, "+");
        requireNumeric(b, "+");
        CalcValue r;
        if (step)
            r = stepBinary("+", a, b);
        else if (isSymbolic(a) && isSymbolic(b)) {
            View va = view(a), vb = view(b);
            if (va.powers.equals(vb.powers))
                r = PowerNormalizer.normalize(va.coeff.add(vb.coeff), va.powers);
            else
                r = numericBinary("+", a, b);
        }
        else
            r = numericBinary("+", a, b);
        notify("+", a, b, r);
        return r;
    }

    public CalcValue subtract(CalcValue a, CalcValue b)
    {
        requireNumeric(a, "-");
        requireNumeric(b, "-");
        CalcValue r;
        if (step)
            r = stepBinary("-", a, b);
        else if (isSymbolic(a) && isSymbolic(b)) {
            View va = view(a), vb = view(b);
            if (va.powers.equals(vb.powers))
                r = PowerNormalizer.normalize(va.coeff.subtract(vb.coeff), va.powers);
            else
                r = numericBinary("-", a, b);
        }
        else
            r = numericBinary("-", a, b);
        notify("-", a, b, r);
        return r;
    }

    public CalcValue multiply(CalcValue a, CalcValue b)
    {
        requireNumeric(a, "*");
        requireNumeric(b, "*");
        CalcValue r;
        if (step)
            r = stepBinary("*", a, b);
        else if (isSymbolic(a) && isSymbolic(b))
            r = mergePowers(a, b, false, false);
        else
            r = numericBinary("*", a, b);
        notify("*", a, b, r);
        return r;
    }

    public CalcValue divide(CalcValue a, CalcValue b)
    {
        requireNumeric(a, "/");
        requireNumeric(b, "/");
        checkNonZero(b, "division");
        CalcValue r;
        if (step)
            r = stepBinary("/", a, b);
        else if (isSymbolic(a) && isSymbolic(b))
            r = mergePowers(a, b, true, false);
        else
            r = numericBinary("/", a, b);
        notify("/", a, b, r);
        return r;
    }

    /** Percentage semantics: {@code a % b = a * b / 100}. True modulo is #mod(a,b). */
    public CalcValue percent(CalcValue a, CalcValue b)
    {
        requireNumeric(a, "%");
        requireNumeric(b, "%");
        CalcValue r;
        if (step)
            r = stepBinary("%", a, b);
        else if (isSymbolic(a) && isSymbolic(b))
            r = mergePowers(a, b, false, true);
        else {
            BigDecimal x = a.toBigDecimal(mc);
            BigDecimal y = b.toBigDecimal(mc);
            r = new NumericValue(x.multiply(y, mc).divide(new BigDecimal(HUNDRED.num()), mc));
        }
        notify("%", a, b, r);
        return r;
    }

    public CalcValue pow(CalcValue base, CalcValue exp)
    {
        requireNumeric(base, "^");
        requireNumeric(exp, "^");
        if (!(exp instanceof ExactValue))
            throw new CalcException("irrational exponent is not supported: " + exp);
        Fraction e = ((ExactValue) exp).getFraction();
        CalcValue r;
        if (step)
            r = stepPow(base, e);
        else if (e.isInteger())
            r = intPow(base, e.intValueExact());
        else
            r = rationalPow(base, e);
        notify("^", base, exp, r);
        return r;
    }

    /** True modulo (truncated-division remainder, sign of dividend). */
    public CalcValue remainder(CalcValue a, CalcValue b)
    {
        requireNumeric(a, "mod");
        requireNumeric(b, "mod");
        checkNonZero(b, "modulo");
        CalcValue r;
        if (step)
            r = stepBinary("mod", a, b);
        else if (a instanceof ExactValue && b instanceof ExactValue) {
            Fraction fa = ((ExactValue) a).getFraction();
            Fraction fb = ((ExactValue) b).getFraction();
            Fraction q = fa.divide(fb);
            BigInteger trunc = q.num().divide(q.den());  // truncates toward zero
            r = exact(fa.subtract(fb.multiply(Fraction.of(trunc))));
        }
        else {
            BigDecimal x = a.toBigDecimal(mc);
            BigDecimal y = b.toBigDecimal(mc);
            r = new NumericValue(x.remainder(y).round(mc));
        }
        notify("mod", a, b, r);
        return r;
    }

    // ------------------------------------------------------------------
    // unary operations
    // ------------------------------------------------------------------

    public CalcValue negate(CalcValue a)
    {
        requireNumeric(a, "neg");
        if (step)
            return new NumericValue(a.toBigDecimal(mc).negate().setScale(settings.getRunningScale(), settings.getRounding()));
        if (a instanceof ExactValue)
            return exact(((ExactValue) a).getFraction().negate());
        if (a instanceof PowerValue) {
            PowerValue p = (PowerValue) a;
            return PowerNormalizer.normalize(p.getCoeff().negate(), p.getPowers());
        }
        return new NumericValue(((NumericValue) a).getValue().negate());
    }

    public CalcValue abs(CalcValue a)
    {
        requireNumeric(a, "abs");
        if (step)
            return new NumericValue(a.toBigDecimal(mc).abs().setScale(settings.getRunningScale(), settings.getRounding()));
        if (a instanceof ExactValue)
            return exact(((ExactValue) a).getFraction().abs());
        if (a instanceof PowerValue) {
            PowerValue p = (PowerValue) a;
            return PowerNormalizer.normalize(p.getCoeff().abs(), p.getPowers());
        }
        return new NumericValue(((NumericValue) a).getValue().abs());
    }

    // ------------------------------------------------------------------
    // comparison
    // ------------------------------------------------------------------

    /**
     * Numeric comparison. Exact vs exact is decided on fractions (zero error);
     * anything involving inexact values compares at working precision + 16
     * guard digits.
     */
    public int compare(CalcValue a, CalcValue b)
    {
        if (a instanceof BooleanValue && b instanceof BooleanValue)
            return Boolean.compare(((BooleanValue) a).getValue(), ((BooleanValue) b).getValue());
        requireNumeric(a, "compare");
        requireNumeric(b, "compare");
        if (!step && a instanceof ExactValue && b instanceof ExactValue)
            return ((ExactValue) a).getFraction().compareTo(((ExactValue) b).getFraction());
        MathContext cmpMc = step ? mc : new MathContext(mc.getPrecision() + 16, mc.getRoundingMode());
        return a.toBigDecimal(cmpMc).compareTo(b.toBigDecimal(cmpMc));
    }

    // ------------------------------------------------------------------
    // internals
    // ------------------------------------------------------------------

    private static boolean isSymbolic(CalcValue v)
    {
        return v instanceof ExactValue || v instanceof PowerValue;
    }

    private static void requireNumeric(CalcValue v, String op)
    {
        if (v instanceof BooleanValue)
            throw new CalcException("boolean operand in '" + op + "'");
    }

    private static void checkNonZero(CalcValue v, String op)
    {
        boolean zero;
        if (v instanceof ExactValue)
            zero = ((ExactValue) v).getFraction().isZero();
        else if (v instanceof PowerValue)
            zero = ((PowerValue) v).getCoeff().isZero();
        else
            zero = ((NumericValue) v).getValue().signum() == 0;
        if (zero)
            throw new CalcException(op + " by zero");
    }

    /** Exact result with the denominator/numerator safety valve. */
    private CalcValue exact(Fraction f)
    {
        if (f.den().bitLength() > MAX_FRACTION_BITS || f.num().bitLength() > MAX_FRACTION_BITS)
            return new NumericValue(f.toBigDecimal(mc));
        return new ExactValue(f);
    }

    private CalcValue numericBinary(String op, CalcValue a, CalcValue b)
    {
        BigDecimal x = a.toBigDecimal(mc);
        BigDecimal y = b.toBigDecimal(mc);
        BigDecimal r;
        switch (op) {
            case "+": r = x.add(y).round(mc); break;
            case "-": r = x.subtract(y).round(mc); break;
            case "*": r = x.multiply(y, mc); break;
            case "/": r = x.divide(y, mc); break;
            default: throw new IllegalStateException(op);
        }
        return new NumericValue(r);
    }

    /** Multiply/divide/percent of two symbolic values: merge exponents, normalize. */
    private CalcValue mergePowers(CalcValue a, CalcValue b, boolean divide, boolean percent)
    {
        View va = view(a), vb = view(b);
        TreeMap<Fraction, Fraction> merged = new TreeMap<>(va.powers);
        for (Map.Entry<Fraction, Fraction> e : vb.powers.entrySet()) {
            Fraction exp = divide ? e.getValue().negate() : e.getValue();
            Fraction old = merged.get(e.getKey());
            Fraction sum = old == null ? exp : old.add(exp);
            if (sum.isZero())
                merged.remove(e.getKey());
            else
                merged.put(e.getKey(), sum);
        }
        Fraction coeff = divide ? va.coeff.divide(vb.coeff) : va.coeff.multiply(vb.coeff);
        if (percent)
            coeff = coeff.divide(HUNDRED);
        return PowerNormalizer.normalize(coeff, merged);
    }

    private CalcValue intPow(CalcValue base, int n)
    {
        if (base instanceof ExactValue) {
            Fraction f = ((ExactValue) base).getFraction();
            if (f.isZero() && n < 0)
                throw new CalcException("zero to a negative power");
            return exact(f.pow(n));
        }
        if (base instanceof PowerValue) {
            PowerValue p = (PowerValue) base;
            if (p.getCoeff().isZero() && n < 0)
                throw new CalcException("zero to a negative power");
            TreeMap<Fraction, Fraction> scaled = new TreeMap<>();
            for (Map.Entry<Fraction, Fraction> e : p.getPowers().entrySet())
                scaled.put(e.getKey(), e.getValue().multiply(Fraction.of(n)));
            return PowerNormalizer.normalize(p.getCoeff().pow(n), scaled);
        }
        BigDecimal x = ((NumericValue) base).getValue();
        if (x.signum() == 0 && n < 0)
            throw new CalcException("zero to a negative power");
        if (n == 0)
            return new ExactValue(Fraction.ONE);
        if (n > 0)
            return new NumericValue(x.pow(n, mc));
        return new NumericValue(BigDecimal.ONE.divide(x.pow(-n, mc), mc));
    }

    private CalcValue rationalPow(CalcValue base, Fraction e)
    {
        if (base instanceof NumericValue) {
            BigDecimal x = ((NumericValue) base).getValue();
            if (x.signum() == 0) {
                if (e.signum() <= 0)
                    throw new CalcException("zero to a non-positive power");
                return new ExactValue(Fraction.ZERO);
            }
            int q = e.den().intValueExact();
            if (x.signum() < 0) {
                if (q % 2 == 0)
                    throw new CalcException("even root of a negative number is not real");
                BigDecimal r = IrrationalEval.power(x.negate(), e, mc);
                if (e.num().testBit(0))
                    r = r.negate();
                return new NumericValue(r);
            }
            return new NumericValue(IrrationalEval.power(x, e, mc));
        }
        // symbolic base: extract sign, factor |coeff|, scale all exponents by e
        View v = view(base);
        Fraction c = v.coeff;
        if (c.isZero()) {
            if (e.signum() <= 0)
                throw new CalcException("zero to a non-positive power");
            return new ExactValue(Fraction.ZERO);
        }
        int sign = 1;
        if (c.signum() < 0) {
            int q = e.den().intValueExact();
            if (q % 2 == 0)
                throw new CalcException("even root of a negative number is not real");
            if (e.num().testBit(0))
                sign = -1;
        }
        TreeMap<Fraction, Fraction> combined = new TreeMap<>();
        for (Map.Entry<Fraction, Integer> f : PowerNormalizer.factor(c.abs()).entrySet()) {
            Fraction exp = e.multiply(Fraction.of(f.getValue()));
            Fraction old = combined.get(f.getKey());
            combined.put(f.getKey(), old == null ? exp : old.add(exp));
        }
        for (Map.Entry<Fraction, Fraction> p : v.powers.entrySet()) {
            Fraction exp = p.getValue().multiply(e);
            Fraction old = combined.get(p.getKey());
            Fraction sum = old == null ? exp : old.add(exp);
            if (sum.isZero())
                combined.remove(p.getKey());
            else
                combined.put(p.getKey(), sum);
        }
        return PowerNormalizer.normalize(Fraction.of(sign), combined);
    }

    // ------------------------------------------------------------------
    // STEP_ROUNDING legacy path
    // ------------------------------------------------------------------

    private CalcValue stepBinary(String op, CalcValue a, CalcValue b)
    {
        BigDecimal x = a.toBigDecimal(mc);
        BigDecimal y = b.toBigDecimal(mc);
        int run = settings.getRunningScale();
        RoundingMode rm = settings.getRounding();
        BigDecimal r;
        switch (op) {
            case "+": r = x.add(y); break;
            case "-": r = x.subtract(y); break;
            case "*": r = x.multiply(y); break;
            case "/": return new NumericValue(x.divide(y, run, rm));
            case "%": return new NumericValue(x.multiply(y).setScale(run, rm)
                    .divide(new BigDecimal(HUNDRED.num()), run, rm));
            case "mod": r = x.remainder(y); break;
            default: throw new IllegalStateException(op);
        }
        return new NumericValue(r.setScale(run, rm));
    }

    private CalcValue stepPow(CalcValue base, Fraction e)
    {
        BigDecimal x = base.toBigDecimal(mc);
        int run = settings.getRunningScale();
        RoundingMode rm = settings.getRounding();
        MathContext work = new MathContext(run + 12, rm);
        if (e.isInteger()) {
            int n = e.intValueExact();
            if (x.signum() == 0 && n < 0)
                throw new CalcException("zero to a negative power");
            BigDecimal r = n >= 0 ? x.pow(n, work) : BigDecimal.ONE.divide(x.pow(-n, work), work);
            return new NumericValue(r.setScale(run, rm));
        }
        if (x.signum() == 0) {
            if (e.signum() <= 0)
                throw new CalcException("zero to a non-positive power");
            return new NumericValue(BigDecimal.ZERO.setScale(run));
        }
        BigDecimal r;
        if (x.signum() < 0) {
            int q = e.den().intValueExact();
            if (q % 2 == 0)
                throw new CalcException("even root of a negative number is not real");
            r = IrrationalEval.power(x.negate(), e, work);
            if (e.num().testBit(0))
                r = r.negate();
        }
        else
            r = IrrationalEval.power(x, e, work);
        return new NumericValue(r.setScale(run, rm));
    }

    // ------------------------------------------------------------------

    private void notify(String op, CalcValue a, CalcValue b, CalcValue r)
    {
        if (listener != null)
            listener.onOperation(op, a, b, r);
    }

    private static View view(CalcValue v)
    {
        if (v instanceof ExactValue)
            return new View(((ExactValue) v).getFraction(), new TreeMap<Fraction, Fraction>());
        PowerValue p = (PowerValue) v;
        return new View(p.getCoeff(), p.getPowers());
    }

    private static final class View
    {
        final Fraction coeff;

        final Map<Fraction, Fraction> powers;

        View(Fraction coeff, Map<Fraction, Fraction> powers)
        {
            this.coeff = coeff;
            this.powers = powers;
        }
    }
}
