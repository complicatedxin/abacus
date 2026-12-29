package com.zincyanide.math.engine.ast;

import com.zincyanide.math.engine.EvalContext;
import com.zincyanide.math.value.CalcValue;

/**
 * An immutable AST node. Nodes carry no precision configuration — all settings
 * are read from the {@link EvalContext} at evaluation time, so a parsed
 * expression can be cached and re-evaluated under different settings.
 */
public interface CalcNode
{
    CalcValue eval(EvalContext ctx);

    int getStartPosition();
}
