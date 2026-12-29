package com.zincyanide.math.number;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Immutable exact rational number: BigInteger numerator / denominator,
 * always normalized (denominator &gt; 0, gcd(num, den) = 1).
 *
 * <p>This is the value-level realization of "simplify the equation before
 * computing": every arithmetic step reduces the fraction, so rational
 * expressions like {@code 1/200*100} or {@code (1/3)*3} stay exact and the
 * only rounding happens once, at the output.
 *
 * <p>Decimal literals are parsed from their string form (never via double),
 * so {@code 0.1} is exactly 1/10.
 */
public final class Fraction implements Comparable<Fraction>
{
    public static final Fraction ZERO = new Fraction(BigInteger.ZERO, BigInteger.ONE);

    public static final Fraction ONE = new Fraction(BigInteger.ONE, BigInteger.ONE);

    public static final Fraction TWO = new Fraction(BigInteger.valueOf(2), BigInteger.ONE);

    public static final Fraction TEN = new Fraction(BigInteger.TEN, BigInteger.ONE);

    public static final Fraction HUNDRED = new Fraction(BigInteger.valueOf(100), BigInteger.ONE);

    public static final Fraction HALF = new Fraction(BigInteger.ONE, BigInteger.valueOf(2));

    private final BigInteger num;

    private final BigInteger den;

    private Fraction(BigInteger num, BigInteger den)
    {
        this.num = num;
        this.den = den;
    }

    public static Fraction of(BigInteger num, BigInteger den)
    {
        if (den.signum() == 0)
            throw new ArithmeticException("fraction denominator is zero");
        if (den.signum() < 0) {
            num = num.negate();
            den = den.negate();
        }
        BigInteger gcd = num.gcd(den);
        if (!gcd.equals(BigInteger.ONE)) {
            num = num.divide(gcd);
            den = den.divide(gcd);
        }
        return new Fraction(num, den);
    }

    public static Fraction of(BigInteger n)
    {
        return new Fraction(n, BigInteger.ONE);
    }

    public static Fraction of(long n)
    {
        return of(BigInteger.valueOf(n));
    }

    public static Fraction of(long num, long den)
    {
        return of(BigInteger.valueOf(num), BigInteger.valueOf(den));
    }

    /** Parse a decimal string (plain, scientific notation, leading sign) exactly. */
    public static Fraction parse(String s)
    {
        return fromBigDecimal(new BigDecimal(s));
    }

    public static Fraction fromBigDecimal(BigDecimal bd)
    {
        BigInteger unscaled = bd.unscaledValue();
        int scale = bd.scale();
        if (scale >= 0)
            return of(unscaled, BigInteger.TEN.pow(scale));
        return of(unscaled.multiply(BigInteger.TEN.pow(-scale)), BigInteger.ONE);
    }

    /**
     * Convert any Number exactly where possible. Double/Float go through
     * {@code toString()} (shortest round-trip representation), so the caller's
     * binary floating point error is not amplified — but it cannot be undone;
     * pass BigDecimal or String for full exactness.
     */
    public static Fraction fromNumber(Number n)
    {
        if (n == null)
            throw new NullPointerException("number is null");
        if (n instanceof BigDecimal)
            return fromBigDecimal((BigDecimal) n);
        if (n instanceof BigInteger)
            return of((BigInteger) n);
        if (n instanceof Long || n instanceof Integer || n instanceof Short || n instanceof Byte)
            return of(n.longValue());
        return parse(n.toString());
    }

    public BigInteger num()
    {
        return num;
    }

    public BigInteger den()
    {
        return den;
    }

    public Fraction add(Fraction o)
    {
        return of(num.multiply(o.den).add(o.num.multiply(den)), den.multiply(o.den));
    }

    public Fraction subtract(Fraction o)
    {
        return of(num.multiply(o.den).subtract(o.num.multiply(den)), den.multiply(o.den));
    }

    public Fraction multiply(Fraction o)
    {
        return of(num.multiply(o.num), den.multiply(o.den));
    }

    public Fraction divide(Fraction o)
    {
        if (o.num.signum() == 0)
            throw new ArithmeticException("division by zero");
        return of(num.multiply(o.den), den.multiply(o.num));
    }

    public Fraction negate()
    {
        return new Fraction(num.negate(), den);
    }

    public Fraction abs()
    {
        return num.signum() < 0 ? negate() : this;
    }

    public Fraction reciprocal()
    {
        if (num.signum() == 0)
            throw new ArithmeticException("reciprocal of zero");
        return of(den, num);
    }

    /** Exact integer power. {@code 0^0 = 1} by convention; {@code 0^n} for n&lt;0 throws. */
    public Fraction pow(int n)
    {
        if (n == 0)
            return ONE;
        if (n > 0)
            return of(num.pow(n), den.pow(n));
        if (num.signum() == 0)
            throw new ArithmeticException("zero to a negative power");
        return of(den.pow(-n), num.pow(-n));
    }

    public boolean isZero()
    {
        return num.signum() == 0;
    }

    public boolean isOne()
    {
        return num.equals(BigInteger.ONE) && den.equals(BigInteger.ONE);
    }

    public boolean isInteger()
    {
        return den.equals(BigInteger.ONE);
    }

    public int signum()
    {
        return num.signum();
    }

    /** Exact int value; throws if not an integer or out of int range. */
    public int intValueExact()
    {
        if (!isInteger() || num.bitLength() >= 32)
            throw new ArithmeticException("not an int-sized integer: " + this);
        return num.intValue();
    }

    public BigDecimal toBigDecimal(MathContext mc)
    {
        return new BigDecimal(num).divide(new BigDecimal(den), mc);
    }

    public BigDecimal toBigDecimal(int scale, RoundingMode rounding)
    {
        return new BigDecimal(num).divide(new BigDecimal(den), scale, rounding);
    }

    @Override
    public int compareTo(Fraction o)
    {
        return num.multiply(o.den).compareTo(o.num.multiply(den));
    }

    @Override
    public boolean equals(Object obj)
    {
        if (this == obj)
            return true;
        if (!(obj instanceof Fraction))
            return false;
        Fraction o = (Fraction) obj;
        return num.equals(o.num) && den.equals(o.den);
    }

    @Override
    public int hashCode()
    {
        return 31 * num.hashCode() + den.hashCode();
    }

    @Override
    public String toString()
    {
        return isInteger() ? num.toString() : num + "/" + den;
    }
}
