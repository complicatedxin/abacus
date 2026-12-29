package com.zincyanide.math.value;

import com.zincyanide.math.arithmetic.IrrationalEval;
import com.zincyanide.math.number.Fraction;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * Symbolic power product: {@code coeff × ∏ base^exp}, zero error.
 *
 * <p>Invariants (established by
 * {@link com.zincyanide.math.arithmetic.PowerNormalizer#normalize}):
 * bases are integers &gt; 1 (primes, or unfactorable atomic composites),
 * exponents are non-zero rationals with at least one non-integer (otherwise
 * the value collapses to {@link ExactValue}), the sign lives in the coefficient.
 *
 * <p>Multiplication/division merges exponents, so cancellations like
 * {@code 2^0.5 * 2^0.5 = 2} or {@code 2^0.5 * 8^0.5 = 4} are exact and need
 * no numerical precision policy at all.
 */
public final class PowerValue extends CalcValue
{
    private final Fraction coeff;

    private final Map<Fraction, Fraction> powers;

    public PowerValue(Fraction coeff, Map<Fraction, Fraction> powers)
    {
        this.coeff = coeff;
        this.powers = Collections.unmodifiableMap(new TreeMap<>(powers));
    }

    public Fraction getCoeff()
    {
        return coeff;
    }

    public Map<Fraction, Fraction> getPowers()
    {
        return powers;
    }

    @Override
    public BigDecimal toBigDecimal(MathContext mc)
    {
        MathContext work = new MathContext(mc.getPrecision() + 6, mc.getRoundingMode());
        BigDecimal r = coeff.toBigDecimal(work);
        for (Map.Entry<Fraction, Fraction> e : powers.entrySet()) {
            BigDecimal base = e.getKey().toBigDecimal(work);
            BigDecimal factor = IrrationalEval.power(base, e.getValue(), work);
            r = r.multiply(factor, work);
        }
        return r.round(mc);
    }

    @Override
    public boolean isExact()
    {
        return true;
    }

    @Override
    public String toString()
    {
        StringBuilder sb = new StringBuilder(coeff.toString());
        for (Map.Entry<Fraction, Fraction> e : powers.entrySet()) {
            sb.append(' ').append(e.getKey()).append('^').append(e.getValue());
        }
        return sb.toString();
    }
}
