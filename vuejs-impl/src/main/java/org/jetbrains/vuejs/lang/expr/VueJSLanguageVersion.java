// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang.expr;

import consulo.javascript.ecmascript.lang.BaseEcmaScriptJavaScriptVersion;
import consulo.javascript.ecmascript.lang.EcmaScript12JavaScriptVersion;
import consulo.javascript.ecmascript.psi.impl.resolve.EcmaScript6ResolveHelper;
import consulo.javascript.ide.hightlight.JavaScriptHighlighter;
import consulo.javascript.lang.BaseJavaScriptLanguageVersion;
import consulo.javascript.lang.psi.impl.resolve.JavaScriptVersionWithHelper;
import consulo.javascript.lang.psi.impl.resolve.ResolveHelper;
import consulo.javascript.language.JavaScriptFeature;
import consulo.javascript.language.JavaScriptLanguage;
import consulo.language.editor.highlight.SyntaxHighlighter;
import consulo.language.lexer.Lexer;
import consulo.language.parser.PsiParser;
import org.jetbrains.vuejs.lang.expr.parser.VueJSParser;

import java.util.Objects;
import java.util.Set;

/**
 * The JavaScript of Vue templates: interpolations and directive values, injected as JavaScript with a version per
 * kind of value (JetBrains: the {@code VueJS} dialect, parsed by the {@code VueJSParser} with the attribute info).
 * Not a {@code StandardJavaScriptVersion}: not offered as the JavaScript version of a module.
 */
public abstract class VueJSLanguageVersion extends BaseJavaScriptLanguageVersion implements JavaScriptVersionWithHelper {
    public enum Kind {
        /**
         * {@code {{ expr }}}, {@code v-bind}, {@code v-if} and other directives
         */
        EXPRESSION,
        /**
         * {@code v-on} / {@code @event}: statements
         */
        ON,
        /**
         * {@code v-for="(item, index) in items"}
         */
        FOR,
        /**
         * {@code v-slot="{ item }"} / {@code #name="props"} / {@code slot-scope}: parameters
         */
        SLOT_PROPS
    }

    private final Kind myKind;

    protected VueJSLanguageVersion(String id, Kind kind) {
        super(id, JavaScriptLanguage.INSTANCE);
        myKind = kind;
    }

    public static VueJSLanguageVersion getInstance(Kind kind) {
        VueJSLanguageVersion version = switch (kind) {
            case EXPRESSION -> JavaScriptLanguage.INSTANCE.findVersionByClass(VueJSExpressionLanguageVersion.class);
            case ON -> JavaScriptLanguage.INSTANCE.findVersionByClass(VueJSOnLanguageVersion.class);
            case FOR -> JavaScriptLanguage.INSTANCE.findVersionByClass(VueJSForLanguageVersion.class);
            case SLOT_PROPS -> JavaScriptLanguage.INSTANCE.findVersionByClass(VueJSSlotPropsLanguageVersion.class);
        };
        return Objects.requireNonNull(version, kind.name());
    }

    public Kind getKind() {
        return myKind;
    }

    @Override
    public Set<JavaScriptFeature> getFeatures() {
        return EcmaScript12JavaScriptVersion.getInstance().getFeatures();
    }

    @Override
    public Lexer createLexer() {
        return BaseEcmaScriptJavaScriptVersion.createEcmaScriptLexer(false);
    }

    @Override
    public SyntaxHighlighter getSyntaxHighlighter() {
        return new JavaScriptHighlighter(() -> BaseEcmaScriptJavaScriptVersion.createEcmaScriptLexer(true));
    }

    @Override
    public PsiParser createParser() {
        return new VueJSParser(myKind);
    }

    @Override
    public ResolveHelper getHelper() {
        return EcmaScript6ResolveHelper.INSTANCE;
    }

    @Override
    public String getPresentableName() {
        return "Vue.js";
    }
}
