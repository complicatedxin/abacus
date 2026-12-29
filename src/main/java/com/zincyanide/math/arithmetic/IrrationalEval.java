package com.zincyanide.math.arithmetic;

import com.zincyanide.math.CalcException;
import com.zincyanide.math.number.Fraction;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;

/**
 * Numerical evaluation of irrational fragments at a working precision.
 *
 * <p>Roots use Newton iteration with a double-precision seed (the seed only
 * needs ~16 correct digits; each iteration doubles them) after normalizing the
 * argument into a safe magnitude range. {@link #isqrt(BigInteger)} provides
 * exact integer square roots. All results carry at most ~1 ulp error at the
 * working precision — the Ziv verifier covers correctness of the final rounding.
 */
public final class IrrationalEval
{
    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    private static final int MAX_ROOT_DEGREE = 10000;

    private static final int MAX_POW_EXPONENT = 100000;

    private IrrationalEval() {   }

    /** floor(sqrt(n)) for n >= 0, exact integer Newton iteration. */
    public static BigInteger isqrt(BigInteger n)
    {
        if (n.signum() < 0)
            throw new ArithmeticException("square root of negative integer");
        if (n.signum() == 0)
            return BigInteger.ZERO;
        BigInteger x = BigInteger.ONE.shiftLeft((n.bitLength() + 1) / 2);
        while (true) {
            BigInteger y = x.add(n.divide(x)).shiftRight(1);
            if (y.compareTo(x) >= 0)
                return x;
            x = y;
        }
    }

    /** sqrt(a) for a >= 0, correctly rounded to mc up to ~1 ulp. */
    public static BigDecimal sqrt(BigDecimal a, MathContext mc)
    {
        if (a.signum() < 0)
            throw new CalcException("square root of negative number");
        if (a.signum() == 0)
            return BigDecimal.ZERO;
        MathContext work = new MathContext(mc.getPrecision() + 6, mc.getRoundingMode());
        // normalize a = m * 10^(2k) with m in [1, 100)
        int d = a.precision() - a.scale();
        int twoK = ((d - 1) % 2 == 0) ? (d - 1) : (d - 2);
        BigDecimal m = a.scaleByPowerOfTen(-twoK);
        BigDecimal x = BigDecimal.valueOf(Math.sqrt(m.doubleValue()));
        for (int i = 0; i < iterations(work.getPrecision()); i++) {
            x = x.add(m.divide(x, work)).divide(TWO, work);
        }
        return x.scaleByPowerOfTen(twoK / 2).round(mc);
    }

    /** q-th root of a for a >= 0, q >= 2. */
    public static BigDecimal root(BigDecimal a, int q, MathContext mc)
    {
        if (q < 2)
            throw new IllegalArgumentException("root degree must be >= 2");
        if (q > MAX_ROOT_DEGREE)
            throw new CalcException("root degree too large: " + q);
        if (a.signum() < 0)
            throw new CalcException("even/odd root of negative number must be handled by the caller");
        if (a.signum() == 0)
            return BigDecimal.ZERO;
        if (q == 2)
            return sqrt(a, mc);
        MathContext work = new MathContext(mc.getPrecision() + 6, mc.getRoundingMode());
        // normalize a = m * 10^(q*k) with m in [1, 10^q)
        int d = a.precision() - a.scale();
        int qk = Math.floorDiv(d - 1, q) * q;
        BigDecimal m = a.scaleByPowerOfTen(-qk);
        double md = m.doubleValue();
        BigDecimal x = Double.isInfinite(md) ? BigDecimal.ONE
                : BigDecimal.valueOf(Math.pow(md, 1.0 / q));
        BigDecimal qm1 = BigDecimal.valueOf(q - 1);
        BigDecimal qd = BigDecimal.valueOf(q);
        for (int i = 0; i < iterations(work.getPrecision()); i++) {
            // x = ((q-1)*x + m / x^(q-1)) / q
            x = qm1.multiply(x, work).add(m.divide(x.pow(q - 1, work), work), work).divide(qd, work);
        }
        return x.scaleByPowerOfTen(qk / q).round(mc);
    }

    /**
     * a^e for a &gt; 0 and rational e (sign/zero handling belongs to the caller).
     * Integer exponents use exact BigDecimal.pow; fractional p/q uses q-th root
     * followed by |p|-th power (root first keeps intermediate magnitudes small).
     */
    public static BigDecimal power(BigDecimal a, Fraction e, MathContext mc)
    {
        if (a.signum() <= 0)
            throw new CalcException("power base must be positive here: " + a);
        if (e.isZero())
            return BigDecimal.ONE;
        MathContext work = new MathContext(mc.getPrecision() + 6, mc.getRoundingMode());
        if (e.isInteger()) {
            int n = intExponent(e);
            if (n >= 0)
                return a.pow(n, mc);
            return BigDecimal.ONE.divide(a.pow(-n, work), mc);
        }
        int p = intExponent(e.num().signum() >= 0 ? e.num() : e.num().negate());
        int q = intExponent(e.den());
        if (q > MAX_ROOT_DEGREE)
            throw new CalcException("exponent denominator too large: " + q);
        BigDecimal r = root(a, q, work);
        r = r.pow(p, work);
        if (e.signum() < 0)
            r = BigDecimal.ONE.divide(r, work);
        return r.round(mc);
    }

    private static int intExponent(BigInteger n)
    {
        if (n.bitLength() >= 31)
            throw new CalcException("exponent too large: " + n);
        int v = n.intValue();
        if (v > MAX_POW_EXPONENT)
            throw new CalcException("exponent too large: " + v);
        return v;
    }

    private static int intExponent(Fraction f)
    {
        return intExponent(f.num());
    }

    /** Newton doubles correct digits each step; seed carries ~16. */
    private static int iterations(int targetDigits)
    {
        int digits = 16;
        int it = 1;
        while (digits < targetDigits) {
            digits *= 2;
            it++;
        }
        return it + 1;
    }
}
