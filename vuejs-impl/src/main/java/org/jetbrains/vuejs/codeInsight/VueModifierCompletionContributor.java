package org.jetbrains.vuejs.codeInsight;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.language.Language;
import consulo.language.editor.completion.CompletionContributor;
import consulo.language.editor.completion.CompletionParameters;
import consulo.language.editor.completion.CompletionResultSet;
import consulo.language.editor.completion.CompletionType;
import consulo.language.editor.completion.lookup.LookupElementBuilder;
import consulo.language.psi.PsiElement;
import consulo.xml.language.psi.XmlAttribute;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser.VueDirectiveInfo;
import org.jetbrains.vuejs.codeInsight.attributes.VueModifiers;
import org.jetbrains.vuejs.lang.html.VueLanguage;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static consulo.language.pattern.PlatformPatterns.psiElement;

/**
 * Completes the modifiers of the built-in directives in attribute names: {@code @click.prevent},
 * {@code @keyup.enter}, {@code v-model.trim}, {@code :title.prop}.
 */
@ExtensionImpl
public class VueModifierCompletionContributor extends CompletionContributor {
    public VueModifierCompletionContributor() {
        extend(CompletionType.BASIC, psiElement().withParent(XmlAttribute.class), (parameters, context, result) -> addModifiers(parameters, result));
    }

    @RequiredReadAction
    private static void addModifiers(CompletionParameters parameters, CompletionResultSet result) {
        PsiElement position = parameters.getPosition();
        int prefixLength = parameters.getOffset() - position.getTextRange().getStartOffset();
        if (prefixLength < 0 || prefixLength > position.getTextLength()) {
            return;
        }
        String typed = position.getText().substring(0, prefixLength);
        List<String> modifiers = getModifierVariants(typed);
        if (modifiers == null) {
            return;
        }
        CompletionResultSet modifierResult = result.withPrefixMatcher(typed.substring(typed.lastIndexOf('.') + 1));
        for (String modifier : modifiers) {
            modifierResult.addElement(LookupElementBuilder.create(modifier));
        }
        modifierResult.stopHere();
    }

    /**
     * The modifiers to complete after the typed part of an attribute name ({@code @click.pr}), {@code null} when no
     * modifier is being typed; the modifiers already present are left out.
     */
    @Nullable
    public static List<String> getModifierVariants(String typed) {
        int lastDot = typed.lastIndexOf('.');
        if (lastDot <= 0) {
            return null;
        }
        if (!(VueAttributeNameParser.parse(typed.substring(0, lastDot)) instanceof VueDirectiveInfo directive)) {
            return null;
        }
        String arguments = directive.getArguments();
        List<String> modifiers = VueModifiers.getModifiers(directive.getDirectiveKind(), arguments != null ? arguments : "");
        return modifiers.stream().filter(modifier -> !directive.getModifiers().contains(modifier)).toList();
    }

    @Override
    public Language getLanguage() {
        return VueLanguage.INSTANCE;
    }
}
