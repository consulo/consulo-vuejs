// Copyright 2000-2018 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.vuejs.codeInsight;

import consulo.document.util.TextRange;
import consulo.language.inject.MultiHostInjector;
import consulo.language.inject.MultiHostRegistrar;
import consulo.language.psi.ElementManipulators;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiLanguageInjectionHost;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.xml.language.psi.XmlAttribute;
import consulo.xml.language.psi.XmlAttributeValue;
import consulo.xml.language.psi.XmlTag;
import consulo.xml.language.psi.XmlText;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser.VueAttributeInfo;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser.VueDirectiveInfo;
import org.jetbrains.vuejs.lang.expr.VueJSLanguageVersion;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jspecify.annotations.Nullable;

/**
 * Injects the {@link VueJSLanguageVersion Vue expressions} of templates: {@code {{ }}} interpolations of the text and
 * the values of directives ({@code v-*}, {@code :prop}, {@code @event}, {@code #slot}).
 * <p>
 * Port of the injector of the JetBrains plugin before 2019 (now done by the lexer: {@code VueJSEmbeddedExprTokenType}).
 */
public abstract class VueInjector implements MultiHostInjector {
    public static final String INTERPOLATION_START = "{{";
    public static final String INTERPOLATION_END = "}}";

    @Override
    public void injectLanguages(MultiHostRegistrar registrar, PsiElement host) {
        if (!(host.getContainingFile() instanceof VueFile) || !(host instanceof PsiLanguageInjectionHost injectionHost)
            || !isInTemplate(host)) {
            return;
        }

        if (host instanceof XmlAttributeValue value && value.getParent() instanceof XmlAttribute attribute) {
            VueJSLanguageVersion.Kind kind = getKind(attribute);
            TextRange range = ElementManipulators.getValueTextRange(value);
            if (kind != null && !range.isEmpty()) {
                registrar.startInjecting(VueJSLanguageVersion.getInstance(kind))
                    .addPlace(null, null, injectionHost, range)
                    .doneInjecting();
            }
        }
        else if (host instanceof XmlText) {
            String text = host.getText();
            int start = text.indexOf(INTERPOLATION_START);
            while (start >= 0) {
                int end = text.indexOf(INTERPOLATION_END, start + INTERPOLATION_START.length());
                if (end < 0) {
                    break;
                }
                TextRange range = new TextRange(start + INTERPOLATION_START.length(), end);
                if (!range.isEmpty()) {
                    registrar.startInjecting(VueJSLanguageVersion.getInstance(VueJSLanguageVersion.Kind.EXPRESSION))
                        .addPlace(null, null, injectionHost, range)
                        .doneInjecting();
                }
                start = text.indexOf(INTERPOLATION_START, end + INTERPOLATION_END.length());
            }
        }
    }

    /**
     * Inside the top-level {@code <template>} (not {@code <script>} / {@code <style>}, not a {@code v-pre} subtree).
     */
    private static boolean isInTemplate(PsiElement host) {
        XmlTag tag = PsiTreeUtil.getParentOfType(host, XmlTag.class);
        boolean inTemplate = false;
        while (tag != null) {
            if (tag.getAttribute("v-pre") != null) {
                return false;
            }
            XmlTag parent = tag.getParentTag();
            if (parent == null) {
                inTemplate = "template".equals(tag.getName());
            }
            tag = parent;
        }
        return inTemplate;
    }

    /**
     * The kind of Vue expression of an attribute value, {@code null} when it isn't one: the
     * {@code parseEmbeddedExpressionInner} of JetBrains' {@code VueJSExtraParser}.
     */
    public static VueJSLanguageVersion.@Nullable Kind getKind(XmlAttribute attribute) {
        XmlTag tag = attribute.getParent();
        VueAttributeInfo info = tag != null ? VueAttributeNameParser.parse(attribute.getName(), tag) : VueAttributeNameParser.parse(attribute.getName());
        if (!info.injectJS()) {
            return null;
        }
        if (info instanceof VueDirectiveInfo directive) {
            return switch (directive.getDirectiveKind()) {
                case FOR -> VueJSLanguageVersion.Kind.FOR;
                case ON -> VueJSLanguageVersion.Kind.ON;
                case SLOT -> VueJSLanguageVersion.Kind.SLOT_PROPS;
                default -> VueJSLanguageVersion.Kind.EXPRESSION;
            };
        }
        return switch (info.getKind()) {
            case SLOT_SCOPE, SCOPE -> VueJSLanguageVersion.Kind.SLOT_PROPS;
            // SCRIPT_GENERIC: TypeScript type parameters, not supported yet
            default -> null;
        };
    }
}
