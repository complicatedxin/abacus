package com.zincyanide.math.listener;

import com.zincyanide.math.value.CalcValue;

/**
 * Hook for process recording. Called by the arithmetic kernel after every
 * binary operation (and pow), in evaluation order.
 */
public interface CalcListener
{
    void onOperation(String op, CalcValue left, CalcValue right, CalcValue result);
}
