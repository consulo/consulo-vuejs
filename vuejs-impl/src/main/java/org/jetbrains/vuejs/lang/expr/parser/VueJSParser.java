// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang.expr.parser;

import com.intellij.lang.javascript.JSElementTypes;
import com.intellij.lang.javascript.JSTokenTypes;
import consulo.javascript.ecmascript.lang.parsing.EcmaScriptExpressionParsing;
import consulo.javascript.ecmascript.lang.parsing.EcmaScriptParser;
import consulo.javascript.ecmascript.lang.parsing.EcmaScriptParsingContext;
import consulo.javascript.lang.parsing.ExpressionParsing;
import consulo.javascript.lang.parsing.JavaScriptParsingContext;
import consulo.javascript.localize.JavaScriptLocalize;
import consulo.language.ast.ASTNode;
import consulo.language.ast.IElementType;
import consulo.language.parser.PsiBuilder;
import consulo.language.version.LanguageVersion;
import consulo.vuejs.localize.VueLocalize;
import org.jetbrains.vuejs.lang.expr.VueJSLanguageVersion;

/**
 * Port of JetBrains' {@code VueJSParser} / {@code VueJSExtraParser} (without the Vue 2 filters and the script
 * generics): the kind of the value comes from the {@link VueJSLanguageVersion} of the injection.
 */
public class VueJSParser extends EcmaScriptParser {
    private static final int EXTRA_VAR_COUNT = 2;

    private final VueJSLanguageVersion.Kind myKind;

    public VueJSParser(VueJSLanguageVersion.Kind kind) {
        myKind = kind;
    }

    @Override
    public ASTNode parse(IElementType root, PsiBuilder originalBuilder, LanguageVersion languageVersion) {
        JavaScriptParsingContext context = createParsingContext();
        PsiBuilder builder = createBuilder(originalBuilder);

        PsiBuilder.Marker rootMarker = builder.mark();
        switch (myKind) {
            case ON -> parseVOn(builder, context);
            case FOR -> parseVFor(builder, context);
            case SLOT_PROPS -> parseSlotPropsExpression(builder, context);
            default -> parseRegularExpression(builder, context);
        }
        // we need to consume the rest of the tokens, even if they are not valid
        parseRest(builder, context, false);
        rootMarker.done(root);
        return builder.getTreeBuilt();
    }

    @Override
    public JavaScriptParsingContext createParsingContext() {
        return new EcmaScriptParsingContext() {
            @Override
            protected ExpressionParsing createExpressionParsing() {
                return new VueJSExpressionParsing(this);
            }
        };
    }

    private void parseRegularExpression(PsiBuilder builder, JavaScriptParsingContext context) {
        PsiBuilder.Marker statement = builder.mark();
        if (parseFilterOptional(builder, context)) {
            statement.done(JSElementTypes.EXPRESSION_STATEMENT);
            return;
        }
        statement.drop();
        if (!builder.eof()) {
            PsiBuilder.Marker mark = builder.mark();
            builder.advanceLexer();
            mark.error(JavaScriptLocalize.javascriptParserMessageExpectedExpression());
            parseRest(builder, context, true);
        }
    }

    /**
     * The filters of Vue 2 ({@code value | capitalize}, {@code value | format('a', 'b')}): a {@code |} of the top level
     * (JetBrains: {@code VueJSExtraParser.parseFilterOptional}).
     */
    private static boolean parseFilterOptional(PsiBuilder builder, JavaScriptParsingContext context) {
        PsiBuilder.Marker pipe = builder.mark();
        VueJSExpressionParsing expressionParsing = (VueJSExpressionParsing) context.getExpressionParsing();
        expressionParsing.myNestingLevel = 0;
        if (!expressionParsing.parseExpressionOptional(builder)) {
            pipe.drop();
            return false;
        }
        while (builder.getTokenType() == JSTokenTypes.OR) {
            builder.advanceLexer();
            if (context.isIdentifierToken(builder, builder.getTokenType())) {
                PsiBuilder.Marker filterName = builder.mark();
                builder.advanceLexer();
                filterName.done(VueJSElementTypes.FILTER_REFERENCE_EXPRESSION);
            }
            else {
                builder.error(JavaScriptLocalize.javascriptParserMessageExpectedIdentifier());
            }
            if (builder.getTokenType() == JSTokenTypes.LPAR) {
                PsiBuilder.Marker arguments = builder.mark();
                expressionParsing.myNestingLevel = 2;
                builder.advanceLexer();
                boolean first = true;
                while (!builder.eof() && builder.getTokenType() != JSTokenTypes.RPAR) {
                    if (!first) {
                        if (builder.getTokenType() != JSTokenTypes.COMMA) {
                            break;
                        }
                        builder.advanceLexer();
                    }
                    first = false;
                    if (!expressionParsing.parseAssignmentExpression(builder)) {
                        builder.error(JavaScriptLocalize.javascriptParserMessageExpectedExpression());
                        break;
                    }
                }
                if (builder.getTokenType() == JSTokenTypes.RPAR) {
                    builder.advanceLexer();
                }
                else {
                    builder.error(JavaScriptLocalize.javascriptParserMessageExpectedRparen());
                }
                arguments.done(VueJSElementTypes.FILTER_ARGUMENTS_LIST);
                expressionParsing.myNestingLevel = 0;
            }
            pipe.done(VueJSElementTypes.FILTER_EXPRESSION);
            pipe = pipe.precede();
        }
        pipe.drop();
        return true;
    }

    /**
     * {@code |} of the top level is a filter (JetBrains: {@code VueJSExpressionParser.getCurrentBinarySignPriority}).
     */
    public static class VueJSExpressionParsing extends EcmaScriptExpressionParsing {
        int myNestingLevel;

        public VueJSExpressionParsing(EcmaScriptParsingContext context) {
            super(context);
        }

        @Override
        protected boolean parseAssignmentExpression(PsiBuilder builder, boolean allowIn) {
            myNestingLevel++;
            try {
                return super.parseAssignmentExpression(builder, allowIn);
            }
            finally {
                myNestingLevel--;
            }
        }

        @Override
        protected boolean isBitwiseOrOperator(PsiBuilder builder) {
            return builder.getTokenType() == JSTokenTypes.OR && myNestingLevel > 1;
        }
    }

    private void parseVOn(PsiBuilder builder, JavaScriptParsingContext context) {
        while (!builder.eof()) {
            if (builder.getTokenType() == JSTokenTypes.SEMICOLON) {
                builder.advanceLexer();
            }
            else if (!parseExpressionStatement(builder, context, true)) {
                builder.error(JavaScriptLocalize.javascriptParserMessageExpectedExpression());
                if (!builder.eof()) {
                    builder.advanceLexer();
                }
            }
        }
    }

    /**
     * An expression in an {@code EXPRESSION_STATEMENT}, the root of a Vue expression (a {@code { a: b }} value
     * is an object literal, not a block).
     */
    private boolean parseExpressionStatement(PsiBuilder builder, JavaScriptParsingContext context, boolean withSemicolon) {
        PsiBuilder.Marker statement = builder.mark();
        if (context.getExpressionParsing().parseExpressionOptional(builder)) {
            if (withSemicolon && builder.getTokenType() == JSTokenTypes.SEMICOLON) {
                builder.advanceLexer();
            }
            statement.done(JSElementTypes.EXPRESSION_STATEMENT);
            return true;
        }
        statement.drop();
        return false;
    }

    private void parseVFor(PsiBuilder builder, JavaScriptParsingContext context) {
        PsiBuilder.Marker vForExpr = builder.mark();
        if (builder.getTokenType() == JSTokenTypes.LPAR) {
            parseVForVariables(builder, context);
        }
        else if (!parseVariableStatement(builder, context)) {
            PsiBuilder.Marker marker = builder.mark();
            if (!builder.eof() && !isInOrOf(builder)) {
                builder.advanceLexer();
            }
            marker.error(JavaScriptLocalize.javascriptParserMessageExpectedIdentifier());
        }
        if (!isInOrOf(builder)) {
            builder.error(VueLocalize.vueParserMessageExpectedInOrOf());
        }
        else {
            builder.advanceLexer();
        }
        context.getExpressionParsing().parseExpression(builder);
        vForExpr.done(VueJSElementTypes.V_FOR_EXPRESSION);
    }

    private static boolean isInOrOf(PsiBuilder builder) {
        return builder.getTokenType() == JSTokenTypes.IN_KEYWORD
            || builder.getTokenType() == JSTokenTypes.OF_KEYWORD
            || (builder.getTokenType() == JSTokenTypes.IDENTIFIER && "of".equals(builder.getTokenText()));
    }

    private boolean parseVariableStatement(PsiBuilder builder, JavaScriptParsingContext context) {
        PsiBuilder.Marker statement = builder.mark();
        if (parseVariable(builder, context)) {
            statement.done(JSElementTypes.VAR_STATEMENT);
            return true;
        }
        statement.drop();
        return false;
    }

    private boolean parseVariable(PsiBuilder builder, JavaScriptParsingContext context) {
        if (context.isIdentifierToken(builder, builder.getTokenType()) && !isInOrOf(builder)) {
            ExpressionParsing.buildTokenElement(JSElementTypes.VARIABLE, builder);
            return true;
        }
        return false;
    }

    private void parseVForVariables(PsiBuilder builder, JavaScriptParsingContext context) {
        PsiBuilder.Marker parenthesis = builder.mark();
        builder.advanceLexer(); // LPAR
        PsiBuilder.Marker varStatement = builder.mark();
        if (parseVariable(builder, context)) {
            int i = 0;
            while (builder.getTokenType() == JSTokenTypes.COMMA && i < EXTRA_VAR_COUNT) {
                builder.advanceLexer();
                if (context.isIdentifierToken(builder, builder.getTokenType())) {
                    ExpressionParsing.buildTokenElement(JSElementTypes.VARIABLE, builder);
                }
                i++;
            }
        }
        if (builder.getTokenType() != JSTokenTypes.RPAR) {
            builder.error(JavaScriptLocalize.javascriptParserMessageExpectedRparen());
            while (!builder.eof() && builder.getTokenType() != JSTokenTypes.RPAR && !isInOrOf(builder)) {
                builder.advanceLexer();
            }
            if (builder.getTokenType() != JSTokenTypes.RPAR) {
                varStatement.done(JSElementTypes.VAR_STATEMENT);
                parenthesis.done(JSElementTypes.PARENTHESIZED_EXPRESSION);
                return;
            }
        }
        varStatement.done(JSElementTypes.VAR_STATEMENT);
        builder.advanceLexer();
        parenthesis.done(JSElementTypes.PARENTHESIZED_EXPRESSION);
    }

    private void parseSlotPropsExpression(PsiBuilder builder, JavaScriptParsingContext context) {
        PsiBuilder.Marker parametersList = builder.mark();
        boolean first = true;
        while (!builder.eof()) {
            if (first) {
                first = false;
            }
            else if (builder.getTokenType() == JSTokenTypes.COMMA) {
                builder.advanceLexer();
            }
            else {
                builder.error(VueLocalize.vueParserMessageExpectedCommaOrEndOfExpression());
                break;
            }
            int offset = builder.getCurrentOffset();
            context.getFunctionParsing().parseParameter(builder, null);
            if (builder.getCurrentOffset() == offset) {
                break;
            }
        }
        parametersList.done(JSElementTypes.PARAMETER_LIST);
        parametersList.precede().done(VueJSElementTypes.SLOT_PROPS_EXPRESSION);
    }

    private void parseRest(PsiBuilder builder, JavaScriptParsingContext context, boolean initialReported) {
        boolean reported = initialReported;
        while (!builder.eof()) {
            if (builder.getTokenType() == JSTokenTypes.SEMICOLON) {
                PsiBuilder.Marker mark = builder.mark();
                builder.advanceLexer();
                mark.error(VueLocalize.vueParserMessageStatementsNotAllowed());
                reported = true;
            }
            else {
                boolean justReported = false;
                if (!reported) {
                    builder.error(VueLocalize.vueParserMessageExpectedEndOfExpression());
                    reported = true;
                    justReported = true;
                }
                if (!context.getExpressionParsing().parseExpressionOptional(builder)) {
                    if (!justReported) {
                        PsiBuilder.Marker mark = builder.mark();
                        builder.advanceLexer();
                        mark.error(JavaScriptLocalize.javascriptParserMessageExpectedExpression());
                    }
                    else {
                        builder.advanceLexer();
                    }
                }
                else {
                    reported = false;
                }
            }
        }
    }
}
