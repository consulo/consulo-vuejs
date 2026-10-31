package org.jetbrains.vuejs.codeInsight.refs;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.document.util.TextRange;
import consulo.language.Language;
import consulo.language.pattern.PlatformPatterns;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiReference;
import consulo.language.psi.PsiReferenceBase;
import consulo.language.psi.PsiReferenceContributor;
import consulo.language.psi.PsiReferenceProvider;
import consulo.language.psi.PsiReferenceRegistrar;
import consulo.language.util.ProcessingContext;
import consulo.xml.language.psi.XmlAttribute;
import consulo.xml.language.psi.XmlTag;
import org.jetbrains.vuejs.codeInsight.VueDirectives;
import org.jetbrains.vuejs.codeInsight.VueSlots;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jetbrains.vuejs.lang.html.VueLanguage;
import org.jspecify.annotations.Nullable;

/**
 * The references of the attribute names of templates (Consulo's replacement of JetBrains' PolySymbols references):
 * the directive of {@code v-focus} / {@code v-focus:arg.mod}, the slot of {@code #header} / {@code v-slot:header}.
 */
@ExtensionImpl
public class VueReferenceContributor extends PsiReferenceContributor {
    @Override
    public void registerReferenceProviders(PsiReferenceRegistrar registrar) {
        registrar.registerReferenceProvider(PlatformPatterns.psiElement(XmlAttribute.class), new PsiReferenceProvider() {
            @Override
            @RequiredReadAction
            public PsiReference[] getReferencesByElement(PsiElement element, ProcessingContext context) {
                if (!(element instanceof XmlAttribute attribute) || !(attribute.getContainingFile() instanceof VueFile)) {
                    return PsiReference.EMPTY_ARRAY;
                }
                String name = attribute.getName();
                VueAttributeNameParser.VueAttributeInfo info = VueAttributeNameParser.parse(name);
                if (!(info instanceof VueAttributeNameParser.VueDirectiveInfo directive)) {
                    return PsiReference.EMPTY_ARRAY;
                }
                if (directive.getDirectiveKind() == VueAttributeNameParser.VueDirectiveKind.SLOT) {
                    String slot = directive.getArguments() == null || directive.getArguments().isEmpty() ? VueSlots.DEFAULT_SLOT : directive.getArguments();
                    int start = directive.isShorthand() ? 1 : name.indexOf(':') + 1;
                    TextRange range = directive.getArguments() == null || directive.getArguments().isEmpty() || start <= 0
                        ? new TextRange(0, directive.isShorthand() ? 1 : name.length())
                        : TextRange.from(start, slot.length());
                    return new PsiReference[]{new SlotReference(attribute, range, slot)};
                }
                if (directive.isShorthand()) {
                    return PsiReference.EMPTY_ARRAY;
                }
                // v-focus: the directive name after "v-"
                return new PsiReference[]{new DirectiveReference(attribute, TextRange.from(2, directive.getName().length()), directive.getName())};
            }
        });
    }

    @Override
    public Language getLanguage() {
        return VueLanguage.INSTANCE;
    }

    /**
     * {@code focus} of {@code v-focus}: the declaration of the directive.
     */
    public static class DirectiveReference extends PsiReferenceBase<XmlAttribute> {
        private final String myDirective;

        DirectiveReference(XmlAttribute attribute, TextRange range, String directive) {
            super(attribute, range, true);
            myDirective = directive;
        }

        @Nullable
        @Override
        @RequiredReadAction
        public PsiElement resolve() {
            return getElement().getContainingFile() instanceof VueFile vueFile ? VueDirectives.findDirective(vueFile, myDirective) : null;
        }

        @Override
        @RequiredReadAction
        public Object[] getVariants() {
            return getElement().getContainingFile() instanceof VueFile vueFile
                ? VueDirectives.getDirectives(vueFile).keySet().stream().map(name -> "v-" + name).toArray()
                : EMPTY_ARRAY;
        }
    }

    /**
     * {@code header} of {@code #header}: the {@code <slot name="header">} of the component the slot is given to.
     */
    public static class SlotReference extends PsiReferenceBase<XmlAttribute> {
        private final String mySlot;

        SlotReference(XmlAttribute attribute, TextRange range, String slot) {
            super(attribute, range, true);
            mySlot = slot;
        }

        @Nullable
        @Override
        @RequiredReadAction
        public PsiElement resolve() {
            XmlTag tag = getElement().getParent();
            return tag != null ? VueSlots.findSlot(tag, mySlot) : null;
        }

        @Override
        @RequiredReadAction
        public Object[] getVariants() {
            XmlTag tag = getElement().getParent();
            return tag != null ? VueSlots.getSlots(tag).keySet().toArray() : EMPTY_ARRAY;
        }
    }
}
