package org.jetbrains.vuejs.inspections;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.language.Language;
import consulo.language.ast.ASTNode;
import consulo.language.editor.inspection.LocalInspectionToolSession;
import consulo.language.editor.inspection.ProblemHighlightType;
import consulo.language.editor.inspection.ProblemsHolder;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiElementVisitor;
import consulo.localize.LocalizeValue;
import consulo.vuejs.localize.VueLocalize;
import consulo.xml.language.psi.XmlAttribute;
import consulo.xml.language.psi.XmlElementVisitor;
import consulo.xml.language.psi.XmlTag;
import consulo.xml.language.psi.XmlTokenType;
import org.jetbrains.vuejs.codeInsight.VueUtil;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser.VueAttributeInfo;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser.VueAttributeKind;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser.VueDirectiveInfo;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser.VueDirectiveKind;
import org.jetbrains.vuejs.codeInsight.tags.VueElementDescriptor;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jetbrains.vuejs.model.webTypes.VueWebTypesComponent;
import org.jspecify.annotations.Nullable;

/**
 * Deprecated symbols (JetBrains: {@code VueDeprecatedSymbolInspection}, a PolySymbols inspection there): the
 * deprecated attributes of Vue ({@code slot}, {@code slot-scope}, {@code scope}), and the components / props marked
 * {@code deprecated} in the web-types of a library.
 */
@ExtensionImpl
public class VueDeprecatedSymbolInspection extends VueInspectionBase {
    @Override
    public PsiElementVisitor buildVisitor(ProblemsHolder holder, boolean isOnTheFly, LocalInspectionToolSession session, Object state) {
        return new XmlElementVisitor() {
            @Override
            @RequiredReadAction
            public void visitXmlTag(XmlTag tag) {
                if (tag.getContainingFile() instanceof VueFile
                    && tag.getDescriptor() instanceof VueElementDescriptor descriptor
                    && descriptor.getDeclaration() instanceof VueWebTypesComponent component
                    && component.isDeprecated()) {
                    ASTNode name = tag.getNode().findChildByType(XmlTokenType.XML_NAME);
                    PsiElement nameElement = name != null ? name.getPsi() : null;
                    report(holder, nameElement != null ? nameElement : tag, tag.getName());
                }
            }

            @Override
            @RequiredReadAction
            public void visitXmlAttribute(XmlAttribute attribute) {
                XmlTag tag = attribute.getParent();
                if (tag == null || !(attribute.getContainingFile() instanceof VueFile)) {
                    return;
                }
                PsiElement name = attribute.getNameElement();
                VueAttributeInfo info = VueAttributeNameParser.parse(attribute.getName(), tag);
                if (info.getKind().isDeprecated()) {
                    report(holder, name != null ? name : attribute, attribute.getName());
                    return;
                }
                String prop = getPropName(info);
                if (prop != null
                    && tag.getDescriptor() instanceof VueElementDescriptor descriptor
                    && descriptor.getDeclaration() instanceof VueWebTypesComponent component
                    && (component.isDeprecatedProp(prop) || component.isDeprecatedProp(VueUtil.toAsset(prop)))) {
                    report(holder, name != null ? name : attribute, prop);
                }
            }
        };
    }

    /**
     * {@code title} of {@code title="..."} / {@code :title} / {@code v-bind:title}.
     */
    @Nullable
    private static String getPropName(VueAttributeInfo info) {
        if (info.getKind() == VueAttributeKind.PLAIN) {
            return info.getName();
        }
        return info instanceof VueDirectiveInfo directive && directive.getDirectiveKind() == VueDirectiveKind.BIND ? directive.getArguments() : null;
    }

    private static void report(ProblemsHolder holder, PsiElement element, String symbol) {
        holder.newProblem(VueLocalize.vueInspectionMessageDeprecatedSymbol(symbol))
            .range(element)
            .highlightType(ProblemHighlightType.LIKE_DEPRECATED)
            .create();
    }

    @Nullable
    @Override
    public Language getLanguage() {
        return null;
    }

    @Override
    public LocalizeValue getDisplayName() {
        return VueLocalize.vueInspectionDisplayNameDeprecatedSymbol();
    }
}
