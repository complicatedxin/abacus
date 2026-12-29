/*
 * Copyright 2002-2022 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Modifications for abacus: stripped to the pure numeric grammar — removed
 * type/constructor/method/property/bean references, collections, indexers,
 * projections, selections, assignment, elvis, instanceof/matches/between and
 * increment/decrement; builds abacus' own AST nodes; own ParseException;
 * no Spring runtime dependency. Precedence and associativity follow SpEL
 * (notably '^' is non-chaining, relational operators are non-chaining).
 * Derived from Spring Framework 5.3.22 (spring-expression InternalSpelExpressionParser).
 */
package com.zincyanide.math.engine;

import com.zincyanide.math.engine.ast.BooleanLiteral;
import com.zincyanide.math.engine.ast.CalcNode;
import com.zincyanide.math.engine.ast.Comparison;
import com.zincyanide.math.engine.ast.FunctionReference;
import com.zincyanide.math.engine.ast.LogicalAnd;
import com.zincyanide.math.engine.ast.LogicalOr;
import com.zincyanide.math.engine.ast.NumberLiteral;
import com.zincyanide.math.engine.ast.OpDivide;
import com.zincyanide.math.engine.ast.OpMinus;
import com.zincyanide.math.engine.ast.OpMod;
import com.zincyanide.math.engine.ast.OpMultiply;
import com.zincyanide.math.engine.ast.OpPlus;
import com.zincyanide.math.engine.ast.OpPow;
import com.zincyanide.math.engine.ast.Ternary;
import com.zincyanide.math.engine.ast.UnaryMinus;
import com.zincyanide.math.engine.ast.UnaryNot;
import com.zincyanide.math.engine.ast.UnaryPlus;
import com.zincyanide.math.engine.ast.VariableReference;
import com.zincyanide.math.number.Fraction;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/**
 * Recursive-descent parser for the numeric expression grammar:
 * <pre>
 * expression  := logicalOr ('?' expression ':' expression)?
 * logicalOr   := logicalAnd (('or' | '||') logicalAnd)*
 * logicalAnd  := relational (('and' | '&amp;&amp;') relational)*
 * relational  := sum (relop sum)?
 * sum         := product (('+' | '-') product)*
 * product     := power (('*' | '/' | '%') power)*
 * power       := unary ('^' unary)?
 * unary       := ('+' | '-' | '!') unary | primary
 * primary     := number | 'true' | 'false' | '(' expression ')'
 *              | '#' identifier ('(' arguments ')')?
 * </pre>
 */
public final class ExpressionParser
{
    private String expressionString;

    private List<Token> tokens;

    private int pointer;

    public CalcNode parse(String expressionString)
    {
        this.expressionString = expressionString;
        this.tokens = new Tokenizer(expressionString).process();
        this.pointer = 0;
        if (tokens.isEmpty())
            throw new ParseException(expressionString, 0, "empty expression");
        CalcNode node = eatExpression();
        Token t = peek();
        if (t != null)
            throw new ParseException(expressionString, t.startPos,
                    "unexpected token after expression: " + describe(t));
        return node;
    }

    private CalcNode eatExpression()
    {
        CalcNode expr = eatLogicalOr();
        Token t = peek();
        if (t != null && t.kind == TokenKind.QMARK) {
            take();
            CalcNode ifTrue = eatExpression();
            eat(TokenKind.COLON);
            CalcNode ifFalse = eatExpression();
            return new Ternary(t.startPos, expr, ifTrue, ifFalse);
        }
        return expr;
    }

    private CalcNode eatLogicalOr()
    {
        CalcNode expr = eatLogicalAnd();
        while (peekIdentifierToken("or") || peekKind(TokenKind.SYMBOLIC_OR)) {
            Token t = take();
            CalcNode rh = eatLogicalAnd();
            expr = new LogicalOr(t.startPos, expr, rh);
        }
        return expr;
    }

    private CalcNode eatLogicalAnd()
    {
        CalcNode expr = eatRelational();
        while (peekIdentifierToken("and") || peekKind(TokenKind.SYMBOLIC_AND)) {
            Token t = take();
            CalcNode rh = eatRelational();
            expr = new LogicalAnd(t.startPos, expr, rh);
        }
        return expr;
    }

    private CalcNode eatRelational()
    {
        CalcNode expr = eatSum();
        Token t = peek();
        if (t != null && t.isNumericRelationalOperator()) {
            take();
            CalcNode rh = eatSum();
            return new Comparison(t.startPos, comparisonOp(t.kind), expr, rh);
        }
        return expr;
    }

    private static Comparison.Op comparisonOp(TokenKind kind)
    {
        switch (kind) {
            case LT: return Comparison.Op.LT;
            case LE: return Comparison.Op.LE;
            case GT: return Comparison.Op.GT;
            case GE: return Comparison.Op.GE;
            case EQ: return Comparison.Op.EQ;
            case NE: return Comparison.Op.NE;
            default: throw new IllegalStateException(kind.toString());
        }
    }

    private CalcNode eatSum()
    {
        CalcNode expr = eatProduct();
        while (peekKind(TokenKind.PLUS) || peekKind(TokenKind.MINUS)) {
            Token t = take();
            CalcNode rh = eatProduct();
            expr = t.kind == TokenKind.PLUS
                    ? new OpPlus(t.startPos, expr, rh)
                    : new OpMinus(t.startPos, expr, rh);
        }
        return expr;
    }

    private CalcNode eatProduct()
    {
        CalcNode expr = eatPower();
        while (peekKind(TokenKind.STAR) || peekKind(TokenKind.DIV) || peekKind(TokenKind.MOD)) {
            Token t = take();
            CalcNode rh = eatPower();
            if (t.kind == TokenKind.STAR)
                expr = new OpMultiply(t.startPos, expr, rh);
            else if (t.kind == TokenKind.DIV)
                expr = new OpDivide(t.startPos, expr, rh);
            else
                expr = new OpMod(t.startPos, expr, rh);
        }
        return expr;
    }

    private CalcNode eatPower()
    {
        CalcNode expr = eatUnary();
        if (peekKind(TokenKind.POWER)) {
            Token t = take();
            CalcNode rh = eatUnary();
            return new OpPow(t.startPos, expr, rh);
        }
        return expr;
    }

    private CalcNode eatUnary()
    {
        Token t = peek();
        if (t != null && (t.kind == TokenKind.PLUS || t.kind == TokenKind.MINUS || t.kind == TokenKind.NOT)) {
            take();
            CalcNode operand = eatUnary();
            if (t.kind == TokenKind.PLUS)
                return new UnaryPlus(t.startPos, operand);
            if (t.kind == TokenKind.MINUS)
                return new UnaryMinus(t.startPos, operand);
            return new UnaryNot(t.startPos, operand);
        }
        return eatPrimary();
    }

    private CalcNode eatPrimary()
    {
        Token t = peek();
        if (t == null)
            throw error(expressionString.length(), "unexpected end of expression");
        switch (t.kind) {
            case LITERAL_INT:
            case LITERAL_LONG:
            case LITERAL_HEXINT:
            case LITERAL_HEXLONG:
            case LITERAL_REAL:
            case LITERAL_REAL_FLOAT:
                take();
                return numberLiteral(t);
            case IDENTIFIER:
                if ("true".equalsIgnoreCase(t.stringValue()) || "false".equalsIgnoreCase(t.stringValue())) {
                    take();
                    return new BooleanLiteral(t.startPos, "true".equalsIgnoreCase(t.stringValue()));
                }
                throw error(t.startPos, "unexpected identifier '" + t.stringValue()
                        + "' (variables and functions require '#')");
            case LPAREN:
                take();
                CalcNode expr = eatExpression();
                eat(TokenKind.RPAREN);
                return expr;
            case HASH:
                take();
                Token name = peek();
                if (name == null || !isIdentifierLike(name))
                    throw error(t.startPos, "expected variable or function name after '#'");
                take();
                if (peekKind(TokenKind.LPAREN))
                    return new FunctionReference(t.startPos, name.stringValue(), eatArguments());
                return new VariableReference(t.startPos, name.stringValue());
            default:
                throw error(t.startPos, "unexpected token: " + describe(t));
        }
    }

    private List<CalcNode> eatArguments()
    {
        eat(TokenKind.LPAREN);
        List<CalcNode> args = new ArrayList<>();
        if (!peekKind(TokenKind.RPAREN)) {
            args.add(eatExpression());
            while (peekKind(TokenKind.COMMA)) {
                take();
                args.add(eatExpression());
            }
        }
        eat(TokenKind.RPAREN);
        return args;
    }

    private CalcNode numberLiteral(Token t)
    {
        String data = t.stringValue();
        try {
            Fraction f;
            switch (t.kind) {
                case LITERAL_INT:
                case LITERAL_LONG:
                    f = Fraction.parse(data);
                    break;
                case LITERAL_HEXINT:
                case LITERAL_HEXLONG:
                    f = Fraction.of(new BigInteger(data, 16));
                    break;
                default: // LITERAL_REAL / LITERAL_REAL_FLOAT: strip F/f/D/d suffix
                    String s = data;
                    char last = s.charAt(s.length() - 1);
                    if (last == 'F' || last == 'f' || last == 'D' || last == 'd')
                        s = s.substring(0, s.length() - 1);
                    f = Fraction.parse(s);
            }
            return new NumberLiteral(t.startPos, f, data);
        }
        catch (NumberFormatException e) {
            throw error(t.startPos, "invalid number: " + data);
        }
    }

    // ------------------------------------------------------------------
    // token stream machinery
    // ------------------------------------------------------------------

    private Token peek()
    {
        return pointer < tokens.size() ? tokens.get(pointer) : null;
    }

    private Token take()
    {
        Token t = peek();
        if (t != null)
            pointer++;
        return t;
    }

    private boolean peekKind(TokenKind kind)
    {
        Token t = peek();
        return t != null && t.kind == kind;
    }

    private boolean peekIdentifierToken(String identifier)
    {
        Token t = peek();
        return t != null && t.kind == TokenKind.IDENTIFIER && identifier.equalsIgnoreCase(t.stringValue());
    }

    /**
     * IDENTIFIER, or the textual form of an operator ("div", "mod", ...) which
     * is acceptable as a variable/function name after '#'. The textual forms
     * occupy the contiguous DIV..NOT ordinal range and carry payload data.
     */
    private boolean isIdentifierLike(Token t)
    {
        if (t.kind == TokenKind.IDENTIFIER)
            return true;
        return t.kind.ordinal() >= TokenKind.DIV.ordinal()
                && t.kind.ordinal() <= TokenKind.NOT.ordinal()
                && t.data != null;
    }

    private Token eat(TokenKind expected)
    {
        Token t = take();
        if (t == null)
            throw error(expressionString.length(), "expected " + expected + " but reached end of expression");
        if (t.kind != expected)
            throw error(t.startPos, "expected " + expected + " but found " + describe(t));
        return t;
    }

    private String describe(Token t)
    {
        return t.kind.hasPayload() ? t.stringValue() : t.kind.toString();
    }

    private ParseException error(int pos, String message)
    {
        return new ParseException(expressionString, pos, message);
    }
}
