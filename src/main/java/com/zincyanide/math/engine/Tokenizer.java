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
 * string literals, collection/navigation/selection/bean-reference/assignment
 * tokens; numeric literal lexing (exponents, L/F/D suffixes, hexadecimal)
 * retained verbatim from Spring. Own ParseException, no Spring runtime.
 * Derived from Spring Framework 5.3.22 (spring-expression).
 */
package com.zincyanide.math.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Tokenizer
{
    // If this gets changed, it must remain sorted...
    private static final String[] ALTERNATIVE_OPERATOR_NAMES =
            {"DIV", "EQ", "GE", "GT", "LE", "LT", "MOD", "NE", "NOT"};

    private static final byte[] FLAGS = new byte[256];

    private static final byte IS_DIGIT = 0x01;

    private static final byte IS_HEXDIGIT = 0x02;

    private static final byte IS_ALPHA = 0x04;

    static {
        for (int ch = '0'; ch <= '9'; ch++) {
            FLAGS[ch] |= IS_DIGIT | IS_HEXDIGIT;
        }
        for (int ch = 'A'; ch <= 'F'; ch++) {
            FLAGS[ch] |= IS_HEXDIGIT;
        }
        for (int ch = 'a'; ch <= 'f'; ch++) {
            FLAGS[ch] |= IS_HEXDIGIT;
        }
        for (int ch = 'A'; ch <= 'Z'; ch++) {
            FLAGS[ch] |= IS_ALPHA;
        }
        for (int ch = 'a'; ch <= 'z'; ch++) {
            FLAGS[ch] |= IS_ALPHA;
        }
    }


    private String expressionString;

    private char[] charsToProcess;

    private int pos;

    private int max;

    private List<Token> tokens = new ArrayList<>();


    public Tokenizer(String inputData)
    {
        this.expressionString = inputData;
        this.charsToProcess = (inputData + "\0").toCharArray();
        this.max = this.charsToProcess.length;
        this.pos = 0;
    }


    public List<Token> process()
    {
        while (this.pos < this.max) {
            char ch = this.charsToProcess[this.pos];
            if (isAlphabetic(ch)) {
                lexIdentifier();
            } else {
                switch (ch) {
                    case '+':
                        pushCharToken(TokenKind.PLUS);
                        break;
                    case '_': // the other way to start an identifier
                        lexIdentifier();
                        break;
                    case '-':
                        pushCharToken(TokenKind.MINUS);
                        break;
                    case ':':
                        pushCharToken(TokenKind.COLON);
                        break;
                    case ',':
                        pushCharToken(TokenKind.COMMA);
                        break;
                    case '*':
                        pushCharToken(TokenKind.STAR);
                        break;
                    case '/':
                        pushCharToken(TokenKind.DIV);
                        break;
                    case '%':
                        pushCharToken(TokenKind.MOD);
                        break;
                    case '(':
                        pushCharToken(TokenKind.LPAREN);
                        break;
                    case ')':
                        pushCharToken(TokenKind.RPAREN);
                        break;
                    case '#':
                        pushCharToken(TokenKind.HASH);
                        break;
                    case '^':
                        pushCharToken(TokenKind.POWER);
                        break;
                    case '!':
                        if (isTwoCharToken(TokenKind.NE)) {
                            pushPairToken(TokenKind.NE);
                        } else {
                            pushCharToken(TokenKind.NOT);
                        }
                        break;
                    case '=':
                        if (isTwoCharToken(TokenKind.EQ)) {
                            pushPairToken(TokenKind.EQ);
                        } else {
                            raiseParseException(this.pos, "'=' is not supported (did you mean '=='?)");
                        }
                        break;
                    case '&':
                        if (isTwoCharToken(TokenKind.SYMBOLIC_AND)) {
                            pushPairToken(TokenKind.SYMBOLIC_AND);
                        } else {
                            raiseParseException(this.pos, "'&' is not supported (did you mean '&&'?)");
                        }
                        break;
                    case '|':
                        if (!isTwoCharToken(TokenKind.SYMBOLIC_OR)) {
                            raiseParseException(this.pos, "'|' is not supported (did you mean '||'?)");
                        }
                        pushPairToken(TokenKind.SYMBOLIC_OR);
                        break;
                    case '?':
                        pushCharToken(TokenKind.QMARK);
                        break;
                    case '$':
                        lexIdentifier();
                        break;
                    case '>':
                        if (isTwoCharToken(TokenKind.GE)) {
                            pushPairToken(TokenKind.GE);
                        } else {
                            pushCharToken(TokenKind.GT);
                        }
                        break;
                    case '<':
                        if (isTwoCharToken(TokenKind.LE)) {
                            pushPairToken(TokenKind.LE);
                        } else {
                            pushCharToken(TokenKind.LT);
                        }
                        break;
                    case '0':
                    case '1':
                    case '2':
                    case '3':
                    case '4':
                    case '5':
                    case '6':
                    case '7':
                    case '8':
                    case '9':
                        lexNumericLiteral(ch == '0');
                        break;
                    case ' ':
                    case '\t':
                    case '\r':
                    case '\n':
                        // drift over white space
                        this.pos++;
                        break;
                    case 0:
                        // hit sentinel at end of value
                        this.pos++;  // will take us to the end
                        break;
                    default:
                        raiseParseException(this.pos, "unexpected character '" + ch + "'");
                }
            }
        }
        return this.tokens;
    }


    // REAL_LITERAL :
    // ('.' (DECIMAL_DIGIT)+ (EXPONENT_PART)? (REAL_TYPE_SUFFIX)?) |
    // ((DECIMAL_DIGIT)+ '.' (DECIMAL_DIGIT)+ (EXPONENT_PART)? (REAL_TYPE_SUFFIX)?) |
    // ((DECIMAL_DIGIT)+ (EXPONENT_PART) (REAL_TYPE_SUFFIX)?) |
    // ((DECIMAL_DIGIT)+ (REAL_TYPE_SUFFIX));
    // fragment INTEGER_TYPE_SUFFIX : ( 'L' | 'l' );
    // fragment EXPONENT_PART : 'e' (SIGN)* (DECIMAL_DIGIT)+ | 'E' (SIGN)* (DECIMAL_DIGIT)+ ;
    // fragment SIGN : '+' | '-' ;
    // fragment REAL_TYPE_SUFFIX : 'F' | 'f' | 'D' | 'd';
    // INTEGER_LITERAL : (DECIMAL_DIGIT)+ (INTEGER_TYPE_SUFFIX)?;
    private void lexNumericLiteral(boolean firstCharIsZero)
    {
        boolean isReal = false;
        int start = this.pos;
        char ch = this.charsToProcess[this.pos + 1];
        boolean isHex = ch == 'x' || ch == 'X';

        // deal with hexadecimal
        if (firstCharIsZero && isHex) {
            this.pos = this.pos + 1;
            do {
                this.pos++;
            }
            while (isHexadecimalDigit(this.charsToProcess[this.pos]));
            if (isChar('L', 'l')) {
                pushHexIntToken(subarray(start + 2, this.pos), true, start, this.pos);
                this.pos++;
            } else {
                pushHexIntToken(subarray(start + 2, this.pos), false, start, this.pos);
            }
            return;
        }

        // real numbers must have leading digits

        // Consume first part of number
        do {
            this.pos++;
        }
        while (isDigit(this.charsToProcess[this.pos]));

        // a '.' indicates this number is a real
        ch = this.charsToProcess[this.pos];
        if (ch == '.') {
            isReal = true;
            int dotpos = this.pos;
            // carry on consuming digits
            do {
                this.pos++;
            }
            while (isDigit(this.charsToProcess[this.pos]));
            if (this.pos == dotpos + 1) {
                // something like '3.' — no member access in the numeric grammar,
                // so this is simply an invalid number
                raiseParseException(dotpos, "invalid number: trailing '.' without digits");
            }
        }

        int endOfNumber = this.pos;

        // Now there may or may not be an exponent

        // Is it a long ?
        if (isChar('L', 'l')) {
            if (isReal) {  // 3.4L - not allowed
                raiseParseException(start, "real number cannot have 'L' suffix");
            }
            pushIntToken(subarray(start, endOfNumber), true, start, endOfNumber);
            this.pos++;
        } else if (isExponentChar(this.charsToProcess[this.pos])) {
            isReal = true;  // if it wasn't before, it is now
            this.pos++;
            char possibleSign = this.charsToProcess[this.pos];
            if (isSign(possibleSign)) {
                this.pos++;
            }

            // exponent digits
            do {
                this.pos++;
            }
            while (isDigit(this.charsToProcess[this.pos]));
            boolean isFloat = false;
            if (isFloatSuffix(this.charsToProcess[this.pos])) {
                isFloat = true;
                endOfNumber = ++this.pos;
            } else if (isDoubleSuffix(this.charsToProcess[this.pos])) {
                endOfNumber = ++this.pos;
            }
            pushRealToken(subarray(start, this.pos), isFloat, start, this.pos);
        } else {
            ch = this.charsToProcess[this.pos];
            boolean isFloat = false;
            if (isFloatSuffix(ch)) {
                isReal = true;
                isFloat = true;
                endOfNumber = ++this.pos;
            } else if (isDoubleSuffix(ch)) {
                isReal = true;
                endOfNumber = ++this.pos;
            }
            if (isReal) {
                pushRealToken(subarray(start, endOfNumber), isFloat, start, endOfNumber);
            } else {
                pushIntToken(subarray(start, endOfNumber), false, start, endOfNumber);
            }
        }
    }

    private void lexIdentifier()
    {
        int start = this.pos;
        do {
            this.pos++;
        }
        while (isIdentifier(this.charsToProcess[this.pos]));
        char[] subarray = subarray(start, this.pos);

        // Check if this is the alternative (textual) representation of an operator
        // (see ALTERNATIVE_OPERATOR_NAMES)
        if ((this.pos - start) == 2 || (this.pos - start) == 3) {
            String asString = new String(subarray).toUpperCase();
            int idx = Arrays.binarySearch(ALTERNATIVE_OPERATOR_NAMES, asString);
            if (idx >= 0) {
                pushOneCharOrTwoCharToken(TokenKind.valueOf(asString), start, subarray);
                return;
            }
        }
        this.tokens.add(new Token(TokenKind.IDENTIFIER, subarray, start, this.pos));
    }

    private void pushIntToken(char[] data, boolean isLong, int start, int end)
    {
        if (isLong) {
            this.tokens.add(new Token(TokenKind.LITERAL_LONG, data, start, end));
        } else {
            this.tokens.add(new Token(TokenKind.LITERAL_INT, data, start, end));
        }
    }

    private void pushHexIntToken(char[] data, boolean isLong, int start, int end)
    {
        if (data.length == 0) {
            raiseParseException(start, "not a valid hexadecimal number: "
                    + this.expressionString.substring(start, Math.min(end + 1, this.expressionString.length())));
        }
        if (isLong) {
            this.tokens.add(new Token(TokenKind.LITERAL_HEXLONG, data, start, end));
        } else {
            this.tokens.add(new Token(TokenKind.LITERAL_HEXINT, data, start, end));
        }
    }

    private void pushRealToken(char[] data, boolean isFloat, int start, int end)
    {
        if (isFloat) {
            this.tokens.add(new Token(TokenKind.LITERAL_REAL_FLOAT, data, start, end));
        } else {
            this.tokens.add(new Token(TokenKind.LITERAL_REAL, data, start, end));
        }
    }

    private char[] subarray(int start, int end)
    {
        return Arrays.copyOfRange(this.charsToProcess, start, end);
    }

    /** Check if this might be a two character token. */
    private boolean isTwoCharToken(TokenKind kind)
    {
        return (kind.tokenChars.length == 2 &&
                this.charsToProcess[this.pos] == kind.tokenChars[0] &&
                this.charsToProcess[this.pos + 1] == kind.tokenChars[1]);
    }

    private void pushCharToken(TokenKind kind)
    {
        this.tokens.add(new Token(kind, this.pos, this.pos + 1));
        this.pos++;
    }

    private void pushPairToken(TokenKind kind)
    {
        this.tokens.add(new Token(kind, this.pos, this.pos + 2));
        this.pos += 2;
    }

    private void pushOneCharOrTwoCharToken(TokenKind kind, int pos, char[] data)
    {
        this.tokens.add(new Token(kind, data, pos, pos + kind.getLength()));
    }

    // ID: ('a'..'z'|'A'..'Z'|'_'|'$') ('a'..'z'|'A'..'Z'|'_'|'$'|'0'..'9')*;
    private boolean isIdentifier(char ch)
    {
        return isAlphabetic(ch) || isDigit(ch) || ch == '_' || ch == '$';
    }

    private boolean isChar(char a, char b)
    {
        char ch = this.charsToProcess[this.pos];
        return ch == a || ch == b;
    }

    private boolean isExponentChar(char ch)
    {
        return ch == 'e' || ch == 'E';
    }

    private boolean isFloatSuffix(char ch)
    {
        return ch == 'f' || ch == 'F';
    }

    private boolean isDoubleSuffix(char ch)
    {
        return ch == 'd' || ch == 'D';
    }

    private boolean isSign(char ch)
    {
        return ch == '+' || ch == '-';
    }

    private boolean isDigit(char ch)
    {
        if (ch > 255) {
            return false;
        }
        return (FLAGS[ch] & IS_DIGIT) != 0;
    }

    private boolean isAlphabetic(char ch)
    {
        if (ch > 255) {
            return false;
        }
        return (FLAGS[ch] & IS_ALPHA) != 0;
    }

    private boolean isHexadecimalDigit(char ch)
    {
        if (ch > 255) {
            return false;
        }
        return (FLAGS[ch] & IS_HEXDIGIT) != 0;
    }

    private void raiseParseException(int start, String message)
    {
        throw new ParseException(this.expressionString, start, message);
    }
}
