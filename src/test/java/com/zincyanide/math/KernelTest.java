package com.zincyanide.math;

import com.zincyanide.math.arithmetic.Arithmetic;
import com.zincyanide.math.arithmetic.IrrationalEval;
import com.zincyanide.math.arithmetic.PowerNormalizer;
import com.zincyanide.math.number.Fraction;
import com.zincyanide.math.value.CalcValue;
import com.zincyanide.math.value.ExactValue;
import com.zincyanide.math.value.PowerValue;
import org.junit.Assert;
import org.junit.Test;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Map;
import java.util.TreeMap;

/**
 * Kernel unit tests: fractions, power normalization, irrational evaluation.
 */
public class KernelTest
{
    private static final MathContext MC = new MathContext(30, RoundingMode.HALF_UP);

    // ------------------------------------------------------------------
    // Fraction
    // ------------------------------------------------------------------

    @Test
    public void fractionBasics()
    {
        Assert.assertEquals(Fraction.of(1, 10), Fraction.parse("0.1"));
        Assert.assertEquals(Fraction.of(202, 25), Fraction.fromNumber(8.08D));
        Assert.assertEquals(Fraction.of(1, 2), Fraction.of(2, 4));           // normalized
        Assert.assertEquals(Fraction.of(-1, 2), Fraction.of(1, -2));          // sign in numerator
        Assert.assertEquals(Fraction.of(3, 2), Fraction.parse("1.5e0"));
        Assert.assertEquals(Fraction.of(3, 200), Fraction.parse("1.5E-2"));
        Assert.assertEquals(Fraction.of(1), Fraction.of(1, 3).add(Fraction.of(2, 3)));
        Assert.assertEquals(Fraction.of(1, 6), Fraction.of(1, 2).multiply(Fraction.of(1, 3)));
        Assert.assertEquals(Fraction.of(3, 2), Fraction.of(1, 2).divide(Fraction.of(1, 3)));
        Assert.assertEquals(Fraction.of(8), Fraction.of(2).pow(3));
        Assert.assertEquals(Fraction.of(1, 8), Fraction.of(2).pow(-3));
        Assert.assertTrue(Fraction.of(1, 3).compareTo(Fraction.of(1, 2)) < 0);
    }

    @Test(expected = ArithmeticException.class)
    public void fractionDivisionByZero()
    {
        Fraction.of(1).divide(Fraction.ZERO);
    }

    @Test
    public void fractionDecimalConversion()
    {
        Assert.assertEquals(new BigDecimal("0.33"), Fraction.of(1, 3).toBigDecimal(2, RoundingMode.HALF_UP));
        Assert.assertEquals(new BigDecimal("0.125"), Fraction.of(1, 8).toBigDecimal(MathContext.UNLIMITED));
    }

    // ------------------------------------------------------------------
    // PowerNormalizer
    // ------------------------------------------------------------------

    @Test
    public void factorization()
    {
        Map<Fraction, Integer> f169 = PowerNormalizer.factor(Fraction.of(169));
        Assert.assertEquals(Integer.valueOf(2), f169.get(Fraction.of(13)));
        Map<Fraction, Integer> f8 = PowerNormalizer.factor(Fraction.of(8));
        Assert.assertEquals(Integer.valueOf(3), f8.get(Fraction.of(2)));
        Map<Fraction, Integer> fHalf = PowerNormalizer.factor(Fraction.HALF);
        Assert.assertEquals(Integer.valueOf(-1), fHalf.get(Fraction.of(2)));
    }

    @Test
    public void collapseToExact()
    {
        TreeMap<Fraction, Fraction> powers = new TreeMap<>();
        powers.put(Fraction.of(2), Fraction.HALF);
        CalcValue sqrt2 = PowerNormalizer.normalize(Fraction.ONE, powers);
        Assert.assertTrue(sqrt2 instanceof PowerValue);

        // 4^(1/2) -> 2 exactly
        powers.clear();
        powers.put(Fraction.of(4), Fraction.HALF);
        CalcValue v = PowerNormalizer.normalize(Fraction.ONE, powers);
        Assert.assertTrue(v instanceof ExactValue);
        Assert.assertEquals(Fraction.of(2), ((ExactValue) v).getFraction());

        // zero coefficient collapses regardless of powers
        powers.clear();
        powers.put(Fraction.of(2), Fraction.HALF);
        Assert.assertTrue(PowerNormalizer.normalize(Fraction.ZERO, powers) instanceof ExactValue);
    }

    // ------------------------------------------------------------------
    // Arithmetic dispatch
    // ------------------------------------------------------------------

    @Test
    public void symbolicCancellation()
    {
        Arithmetic arith = new Arithmetic(CalcSettings.defaults(), MC, null);
        CalcValue sqrt2 = arith.pow(new ExactValue(Fraction.of(2)), new ExactValue(Fraction.HALF));
        Assert.assertTrue(sqrt2 instanceof PowerValue);
        CalcValue product = arith.multiply(sqrt2, sqrt2);
        Assert.assertTrue(product instanceof ExactValue);
        Assert.assertEquals(Fraction.of(2), ((ExactValue) product).getFraction());

        // unlike power terms demote to numeric on addition
        CalcValue sqrt3 = arith.pow(new ExactValue(Fraction.of(3)), new ExactValue(Fraction.HALF));
        CalcValue sum = arith.add(sqrt2, sqrt3);
        Assert.assertFalse(sum.isExact());
    }

    // ------------------------------------------------------------------
    // IrrationalEval
    // ------------------------------------------------------------------

    @Test
    public void integerSqrt()
    {
        Assert.assertEquals(BigInteger.ZERO, IrrationalEval.isqrt(BigInteger.ZERO));
        Assert.assertEquals(BigInteger.ONE, IrrationalEval.isqrt(BigInteger.ONE));
        Assert.assertEquals(BigInteger.ONE, IrrationalEval.isqrt(BigInteger.valueOf(2)));
        Assert.assertEquals(BigInteger.valueOf(2), IrrationalEval.isqrt(BigInteger.valueOf(4)));
        Assert.assertEquals(BigInteger.valueOf(3), IrrationalEval.isqrt(BigInteger.valueOf(15)));
        Assert.assertEquals(BigInteger.TEN.pow(10), IrrationalEval.isqrt(BigInteger.TEN.pow(20)));
    }

    @Test
    public void sqrtDigits()
    {
        BigDecimal sqrt2 = IrrationalEval.sqrt(BigDecimal.valueOf(2), MC);
        Assert.assertEquals(0, sqrt2.compareTo(new BigDecimal("1.41421356237309504880168872421")));
        // tiny and huge magnitudes normalize correctly
        BigDecimal tiny = IrrationalEval.sqrt(new BigDecimal("2e-30"), MC);
        Assert.assertEquals(0, tiny.compareTo(new BigDecimal("1.41421356237309504880168872421E-15")));
        BigDecimal huge = IrrationalEval.sqrt(new BigDecimal("2e30"), MC);
        Assert.assertEquals(0, huge.compareTo(new BigDecimal("1.41421356237309504880168872421E15")));
    }

    @Test
    public void rootsAndPowers()
    {
        Assert.assertEquals(0, IrrationalEval.root(BigDecimal.valueOf(8), 3, MC)
                .compareTo(new BigDecimal("2")));
        Assert.assertEquals(0, IrrationalEval.power(BigDecimal.valueOf(2), Fraction.of(3, 2), MC)
                .compareTo(new BigDecimal("2.82842712474619009760337744842")));
        Assert.assertEquals(0, IrrationalEval.power(BigDecimal.valueOf(2), Fraction.of(-1, 2), MC)
                .compareTo(new BigDecimal("0.707106781186547524400844362105")));
    }
}
