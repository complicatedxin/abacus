package com.zincyanide.math;

/**
 * Runtime exception for evaluation failures: unknown variables/functions,
 * division by zero, unsupported operations (e.g. irrational exponents),
 * type mismatches, and undecidable rounding after Ziv escalation.
 */
public class CalcException extends RuntimeException
{
    public CalcException(String message)
    {
        super(message);
    }

    public CalcException(String message, Throwable cause)
    {
        super(message, cause);
    }
}
