package com.zincyanide.math;

import java.math.RoundingMode;

/**
 * Immutable calculation settings. Construct via {@link Calculator#builder()}.
 *
 * <p>Precision model: the <em>process</em> is governed by significant digits
 * (relative precision, managed internally by the exact/symbolic kernel and the
 * Ziv verifier), the <em>output</em> by decimal places (absolute precision,
 * {@link #getFinalScale()} + {@link #getRounding()}). The legacy
 * {@link CalcMode#STEP_ROUNDING} mode additionally uses {@link #getRunningScale()}
 * to round after every operation.
 */
public final class CalcSettings
{
    public static final int DEFAULT_FINAL_SCALE = 2;

    public static final RoundingMode DEFAULT_ROUNDING = RoundingMode.HALF_UP;

    public static final int DEFAULT_RUNNING_SCALE = 6;

    static final int DEFAULT_ZIV_MAX_ATTEMPTS = 5;

    static final int DEFAULT_ZIV_MAX_DIGITS = 200;

    private final CalcMode mode;

    private final int finalScale;

    private final RoundingMode rounding;

    private final int runningScale;

    private final int zivMaxAttempts;

    private final int zivMaxDigits;

    CalcSettings(CalcMode mode, int finalScale, RoundingMode rounding, int runningScale,
                 int zivMaxAttempts, int zivMaxDigits)
    {
        if (finalScale < 0)
            throw new IllegalArgumentException("finalScale must be >= 0");
        if (runningScale < 0)
            throw new IllegalArgumentException("runningScale must be >= 0");
        if (zivMaxAttempts < 1)
            throw new IllegalArgumentException("zivMaxAttempts must be >= 1");
        if (zivMaxDigits < 1)
            throw new IllegalArgumentException("zivMaxDigits must be >= 1");
        this.mode = mode;
        this.finalScale = finalScale;
        this.rounding = rounding;
        this.runningScale = runningScale;
        this.zivMaxAttempts = zivMaxAttempts;
        this.zivMaxDigits = zivMaxDigits;
    }

    public static CalcSettings defaults()
    {
        return new CalcSettings(CalcMode.EXACT, DEFAULT_FINAL_SCALE, DEFAULT_ROUNDING,
                DEFAULT_RUNNING_SCALE, DEFAULT_ZIV_MAX_ATTEMPTS, DEFAULT_ZIV_MAX_DIGITS);
    }

    public CalcMode getMode()
    {
        return mode;
    }

    public int getFinalScale()
    {
        return finalScale;
    }

    public RoundingMode getRounding()
    {
        return rounding;
    }

    public int getRunningScale()
    {
        return runningScale;
    }

    public int getZivMaxAttempts()
    {
        return zivMaxAttempts;
    }

    public int getZivMaxDigits()
    {
        return zivMaxDigits;
    }

    @Override
    public String toString()
    {
        return "CalcSettings{mode=" + mode +
                ", finalScale=" + finalScale +
                ", rounding=" + rounding +
                ", runningScale=" + runningScale +
                '}';
    }
}
