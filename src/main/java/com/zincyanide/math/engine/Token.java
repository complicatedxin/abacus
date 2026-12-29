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
 * Modifications for abacus: stripped to the pure numeric grammar.
 * Derived from Spring Framework 5.3.22 (spring-expression).
 */
package com.zincyanide.math.engine;

class Token
{
    TokenKind kind;

    String data;

    int startPos;

    int endPos;

    Token(TokenKind tokenKind, int startPos, int endPos)
    {
        this.kind = tokenKind;
        this.startPos = startPos;
        this.endPos = endPos;
    }

    Token(TokenKind tokenKind, char[] tokenData, int startPos, int endPos)
    {
        this(tokenKind, startPos, endPos);
        this.data = new String(tokenData);
    }

    public TokenKind getKind()
    {
        return this.kind;
    }

    public boolean isIdentifier()
    {
        return this.kind == TokenKind.IDENTIFIER;
    }

    public boolean isNumericRelationalOperator()
    {
        return this.kind == TokenKind.GT || this.kind == TokenKind.GE || this.kind == TokenKind.LT ||
                this.kind == TokenKind.LE || this.kind == TokenKind.EQ || this.kind == TokenKind.NE;
    }

    public String stringValue()
    {
        return this.data != null ? this.data : "";
    }

    @Override
    public String toString()
    {
        StringBuilder s = new StringBuilder();
        s.append('[').append(this.kind.toString());
        if (this.kind.hasPayload()) {
            s.append(':').append(this.data);
        }
        s.append(']');
        s.append('(').append(this.startPos).append(',').append(this.endPos).append(')');
        return s.toString();
    }
}
