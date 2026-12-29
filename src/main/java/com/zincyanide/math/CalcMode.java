package com.zincyanide.math;

/**
 * Calculation strategy.
 *
 * <p>{@link #EXACT} (default): rational fragments are computed exactly with
 * BigInteger fractions, irrational fragments are symbolically normalized
 * (power products) and verified by double evaluation (Ziv strategy);
 * rounding happens exactly once, at the output.
 *
 * <p>{@link #STEP_ROUNDING}: legacy mode for business rules that mandate
 * rounding after every operation. Each intermediate result is rounded to
 * {@code runningScale} with the configured rounding mode. Beware: this mode
 * amplifies intermediate rounding error (e.g. {@code 1/200*100} at scale 2
 * yields 1.00 instead of the true 0.50) — it exists for compliance, not accuracy.
 */
public enum CalcMode
{
    EXACT,

    STEP_ROUNDING
}
