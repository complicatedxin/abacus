package com.zincyanide.math.arithmetic;

import com.zincyanide.math.number.Fraction;
import com.zincyanide.math.value.CalcValue;
import com.zincyanide.math.value.ExactValue;
import com.zincyanide.math.value.PowerValue;

import java.math.BigInteger;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Normalizes symbolic power products {@code coeff × ∏ base^exp}.
 *
 * <p>Bases are factored into primes (trial division up to a limit; an
 * unfactorable composite remainder stays an atomic base — this only loses
 * cancellation opportunities, never correctness). Exponents of equal bases
 * merge; when all exponents become integers the product collapses to an
 * exact rational, e.g. {@code 2^(1/2) * 2^(1/2) → 2}, {@code 169^(1/2) → 13},
 * {@code 2^(1/2) * 8^(1/2) → 4}. This eliminates the whole class of
 * "exact tie computed through irrationals" rounding dilemmas.
 */
public final class PowerNormalizer
{
    private static final long TRIAL_LIMIT = 100_000;

    private static final int CACHE_CAP = 4096;

    private static final Map<Fraction, Map<Fraction, Integer>> FACTOR_CACHE = new ConcurrentHashMap<>();

    private PowerNormalizer() {   }

    /**
     * Factor a positive rational into integer bases (primes or atomic composite
     * remainders) with signed integer exponents (denominator factors negative).
     */
    public static Map<Fraction, Integer> factor(Fraction base)
    {
        if (base.signum() <= 0)
            throw new IllegalArgumentException("factor base must be positive: " + base);
        Map<Fraction, Integer> cached = FACTOR_CACHE.get(base);
        if (cached != null)
            return cached;
        Map<Fraction, Integer> out = new TreeMap<>();
        factorInto(base.num(), out, 1);
        factorInto(base.den(), out, -1);
        if (FACTOR_CACHE.size() >= CACHE_CAP)
            FACTOR_CACHE.clear();
        FACTOR_CACHE.put(base, out);
        return out;
    }

    private static void factorInto(BigInteger n, Map<Fraction, Integer> out, int sign)
    {
        if (n.compareTo(BigInteger.ONE) <= 0)
            return;
        long p = 2;
        while (p <= TRIAL_LIMIT) {
            BigInteger bp = BigInteger.valueOf(p);
            if (bp.multiply(bp).compareTo(n) > 0)
                break;
            int cnt = 0;
            while (n.mod(bp).signum() == 0) {
                n = n.divide(bp);
                cnt++;
            }
            if (cnt > 0)
                merge(out, Fraction.of(p), sign * cnt);
            p = (p == 2) ? 3 : p + 2;
        }
        if (n.compareTo(BigInteger.ONE) > 0) {
            // remainder is prime (trial division reached sqrt) or an unfactorable
            // composite — either way it is a valid atomic base
            merge(out, Fraction.of(n), sign);
        }
    }

    private static void merge(Map<Fraction, Integer> out, Fraction base, int exp)
    {
        Integer old = out.get(base);
        int sum = (old == null ? 0 : old) + exp;
        if (sum == 0)
            out.remove(base);
        else
            out.put(base, sum);
    }

    /**
     * Normalize a power product: expand bases to prime/atomic factors, merge
     * exponents, drop zeros, collapse to {@link ExactValue} when all exponents
     * are integers (or the coefficient is zero).
     */
    public static CalcValue normalize(Fraction coeff, Map<Fraction, Fraction> powers)
    {
        if (coeff.isZero())
            return new ExactValue(Fraction.ZERO);
        TreeMap<Fraction, Fraction> expanded = new TreeMap<>();
        for (Map.Entry<Fraction, Fraction> e : powers.entrySet()) {
            Fraction exp = e.getValue();
            Fraction base = e.getKey();
            if (exp.isZero() || base.isOne())
                continue;
            for (Map.Entry<Fraction, Integer> f : factor(base).entrySet()) {
                Fraction contribution = exp.multiply(Fraction.of(f.getValue()));
                Fraction old = expanded.get(f.getKey());
                Fraction sum = old == null ? contribution : old.add(contribution);
                if (sum.isZero())
                    expanded.remove(f.getKey());
                else
                    expanded.put(f.getKey(), sum);
            }
        }
        if (expanded.isEmpty())
            return new ExactValue(coeff);
        boolean allInteger = true;
        for (Fraction exp : expanded.values()) {
            if (!exp.isInteger()) {
                allInteger = false;
                break;
            }
        }
        if (allInteger) {
            BigInteger n = coeff.num();
            BigInteger d = coeff.den();
            for (Map.Entry<Fraction, Fraction> e : expanded.entrySet()) {
                int k = e.getValue().intValueExact();
                BigInteger pk = e.getKey().num().pow(Math.abs(k));
                if (k >= 0)
                    n = n.multiply(pk);
                else
                    d = d.multiply(pk);
            }
            return new ExactValue(Fraction.of(n, d));
        }
        return new PowerValue(coeff, expanded);
    }
}
