package com.zincyanide.math.engine;

/**
 * Parse failure with position information.
 */
public class ParseException extends RuntimeException
{
    private final String expressionString;

    private final int position;

    public ParseException(String expressionString, int position, String message)
    {
        super("Expression [" + expressionString + "] @" + position + ": " + message);
        this.expressionString = expressionString;
        this.position = position;
    }

    public String getExpressionString()
    {
        return expressionString;
    }

    public int getPosition()
    {
        return position;
    }
}
