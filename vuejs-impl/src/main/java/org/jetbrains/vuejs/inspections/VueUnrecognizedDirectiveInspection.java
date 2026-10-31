package org.jetbrains.vuejs.inspections;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.document.util.TextRange;
import consulo.language.Language;
import consulo.language.editor.inspection.LocalInspectionToolSession;
import consulo.language.editor.inspection.ProblemHighlightType;
import consulo.language.editor.inspection.ProblemsHolder;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiElementVisitor;
import consulo.language.psi.PsiReference;
import consulo.localize.LocalizeValue;
import consulo.vuejs.localize.VueLocalize;
import consulo.xml.language.psi.XmlAttribute;
import consulo.xml.language.psi.XmlElementVisitor;
import org.jetbrains.vuejs.codeInsight.refs.VueReferenceContributor;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jspecify.annotations.Nullable;

/**
 * A directive ({@code v-focus}) that is neither a built-in nor declared / registered (JetBrains:
 * {@code VueUnrecognizedDirectiveInspection}, a PolySymbols inspection there).
 */
@ExtensionImpl
public class VueUnrecognizedDirectiveInspection extends VueInspectionBase {
    @Override
    public PsiElementVisitor buildVisitor(ProblemsHolder holder, boolean isOnTheFly, LocalInspectionToolSession session, Object state) {
        return new XmlElementVisitor() {
            @Override
            @RequiredReadAction
            public void visitXmlAttribute(XmlAttribute attribute) {
                if (!(attribute.getContainingFile() instanceof VueFile)) {
                    return;
                }
                for (PsiReference reference : attribute.getReferences()) {
                    if (reference instanceof VueReferenceContributor.DirectiveReference directive && directive.resolve() == null) {
                        PsiElement name = attribute.getNameElement();
                        TextRange range = reference.getRangeInElement();
                        holder.newProblem(VueLocalize.vueInspectionMessageUnrecognizedDirective(range.substring(attribute.getText())))
                            .range(name != null ? name : attribute, range)
                            .highlightType(ProblemHighlightType.WARNING)
                            .create();
                    }
                }
            }
        };
    }

    @Nullable
    @Override
    public Language getLanguage() {
        return null;
    }

    @Override
    public LocalizeValue getDisplayName() {
        return VueLocalize.vueInspectionDisplayNameUnrecognizedDirective();
    }
}
