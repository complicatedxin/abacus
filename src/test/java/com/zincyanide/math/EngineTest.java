package com.zincyanide.math;

import com.zincyanide.math.engine.ParseException;
import org.junit.Assert;
import org.junit.Test;

import java.math.BigDecimal;

/**
 * Vendored-engine grammar and lexing edge cases. Numeric literal lexing is
 * retained from SpEL (exponents, L/F/D suffixes, hexadecimal); precedence and
 * associativity follow SpEL (non-chaining '^' and relational operators).
 */
public class EngineTest
{
    private static BigDecimal eval(String expr)
    {
        return Calculator.builder().build().eval(expr);
    }

    @Test
    public void numericLiteralForms()
    {
        Assert.assertEquals(new BigDecimal("32.00"), eval("0x1F + 1"));
        Assert.assertEquals(new BigDecimal("255.00"), eval("0xFFL"));
        Assert.assertEquals(new BigDecimal("3.00"), eval("2.5F + 0.5"));
        Assert.assertEquals(new BigDecimal("3.00"), eval("3D"));
        Assert.assertEquals(new BigDecimal("5.00"), eval("5L"));
        Assert.assertEquals(new BigDecimal("1000.00"), eval("1e3"));
        Assert.assertEquals(new BigDecimal("0.02"), eval("1.5E-2"));   // 0.015 -> HALF_UP
        Assert.assertEquals(new BigDecimal("7.00"), eval("007"));
        Assert.assertEquals(new BigDecimal("0.50"), eval("0.5"));
    }

    @Test
    public void precedenceAndAssociativity()
    {
        Assert.assertEquals(new BigDecimal("14.00"), eval("2 + 3 * 4"));
        Assert.assertEquals(new BigDecimal("20.00"), eval("(2 + 3) * 4"));
        Assert.assertEquals(new BigDecimal("64.00"), eval("(2^3)^2"));
        Assert.assertEquals(new BigDecimal("-1.00"), eval("-3 + 2"));
        Assert.assertEquals(new BigDecimal("3.00"), eval("+3"));
        Assert.assertEquals(new BigDecimal("3.00"), eval("--3"));
        Assert.assertEquals(new BigDecimal("1.00"), eval("7 - 3 - 3"));   // left assoc
        Assert.assertEquals(new BigDecimal("2.00"), eval("8 / 2 / 2"));   // left assoc
    }

    @Test
    public void textualOperators()
    {
        Assert.assertEquals(new BigDecimal("3.50"), eval("7 div 2"));
        Assert.assertEquals(new BigDecimal("0.30"), eval("10 mod 3"));    // textual mod = percentage
        Assert.assertEquals(Boolean.TRUE, Calculator.builder().build().evalValue("1 eq 1"));
        Assert.assertEquals(Boolean.TRUE, Calculator.builder().build().evalValue("2 ge 2"));
        Assert.assertEquals(Boolean.TRUE, Calculator.builder().build().evalValue("1 lt 2"));
        // textual operator names are valid function names after '#'
        Assert.assertEquals(new BigDecimal("1.00"), eval("#mod(10, 3)"));
    }

    @Test
    public void whitespace()
    {
        Assert.assertEquals(new BigDecimal("3.00"), eval(" 1\t+\r2\n"));
    }

    @Test
    public void parseErrorPositions()
    {
        try {
            Calculator.builder().build().compile("1 + * 2");
            Assert.fail("expected ParseException");
        }
        catch (ParseException e) {
            Assert.assertEquals(4, e.getPosition());
        }
    }

    @Test
    public void removedFeaturesAreParseErrors()
    {
        String[] forbidden = {
                "T(java.lang.Math)",
                "new java.math.BigDecimal('1')",
                "@bean",
                "'string'",
                "\"string\"",
                "{1, 2}",
                "#a[0]",
                "#a.property",
                "#a?.property",
                "1 instanceof T(Integer)",
                "a = 1",
                "1 ?: 2",
                "1++",
                "#a matches 'x'",
                "#a between 1 and 2",
        };
        for (String expr : forbidden) {
            try {
                Calculator.builder().build().compile(expr);
                Assert.fail("expected ParseException for: " + expr);
            }
            catch (ParseException expected) {
                // ok
            }
        }
    }
}
