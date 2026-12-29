package com.zincyanide.math;

import com.zincyanide.math.op.Abacus;
import org.junit.Assert;
import org.junit.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Plain-number facade tests (migrated from the original suite — assertions
 * unchanged; the kernel now computes them exactly via fractions).
 */
public class AbacusTest
{
    @Test
    public void abacus()
    {
        Number b = (byte) 1;
        Number d = 8.08D;
        Assert.assertEquals(new BigDecimal("9.08"), Abacus.add(b, d));
        Assert.assertEquals(new BigDecimal("-7.08"), Abacus.subtract(b, d));
        Assert.assertEquals(new BigDecimal("8.08"), Abacus.multiply(b, d));
        Assert.assertEquals(new BigDecimal("0.12"), Abacus.divide(b, d));
    }

    @Test
    public void divideHonorsRoundingMode()
    {
        // 1/8 = 0.125 exactly at the scale-2 rounding boundary
        Assert.assertEquals(new BigDecimal("0.13"), Abacus.divide(1, 8, 2, RoundingMode.HALF_UP));
        Assert.assertEquals(new BigDecimal("0.12"), Abacus.divide(1, 8, 2, RoundingMode.HALF_DOWN));
        Assert.assertEquals(new BigDecimal("0.12"), Abacus.divide(1, 8, 2, RoundingMode.DOWN));
        Assert.assertEquals(new BigDecimal("0.13"), Abacus.divide(1, 8, 2, RoundingMode.UP));
    }

    @Test
    public void integerPowIsExact()
    {
        Assert.assertEquals(new BigDecimal("1024"), Abacus.pow(2, 10));
        Assert.assertEquals(new BigDecimal("0.008"), Abacus.pow(0.2, 3));
    }

    @Test
    public void fractionalPowGoesThroughKernel()
    {
        // perfect square collapses to an exact result
        Assert.assertEquals(0, Abacus.pow(169, 0.5D).compareTo(new BigDecimal("13")));
        // 2^0.5 at 34 significant digits
        Assert.assertEquals(0, Abacus.pow(2, 0.5D)
                .compareTo(new BigDecimal("1.414213562373095048801688724209698")));
    }
}
