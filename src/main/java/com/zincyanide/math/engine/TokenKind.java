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
 * Modifications for abacus: stripped to the pure numeric grammar (no string,
 * collection, navigation, assignment, selection or bean-reference tokens).
 * Derived from Spring Framework 5.3.22 (spring-expression).
 */
package com.zincyanide.math.engine;

enum TokenKind
{
    LITERAL_INT,

    LITERAL_LONG,

    LITERAL_HEXINT,

    LITERAL_HEXLONG,

    LITERAL_REAL,

    LITERAL_REAL_FLOAT,

    LPAREN("("),

    RPAREN(")"),

    COMMA(","),

    IDENTIFIER,

    COLON(":"),

    HASH("#"),

    PLUS("+"),

    STAR("*"),

    MINUS("-"),

    // DIV..NOT must stay contiguous and ordered: the textual operator forms
    // ("div", "eq", ...) are recognized via this ordinal range (see Tokenizer
    // ALTERNATIVE_OPERATOR_NAMES and ExpressionParser.peekIdentifierLike).
    DIV("/"),

    GE(">="),

    GT(">"),

    LE("<="),

    LT("<"),

    EQ("=="),

    NE("!="),

    MOD("%"),

    NOT("!"),

    QMARK("?"),

    POWER("^"),

    SYMBOLIC_OR("||"),

    SYMBOLIC_AND("&&");


    final char[] tokenChars;

    private final boolean hasPayload;

    TokenKind(String tokenString)
    {
        this.tokenChars = tokenString.toCharArray();
        this.hasPayload = (this.tokenChars.length == 0);
    }

    TokenKind()
    {
        this("");
    }

    @Override
    public String toString()
    {
        return name() + (this.tokenChars.length != 0 ? "(" + new String(this.tokenChars) + ")" : "");
    }

    public boolean hasPayload()
    {
        return this.hasPayload;
    }

    public int getLength()
    {
        return this.tokenChars.length;
    }
}
