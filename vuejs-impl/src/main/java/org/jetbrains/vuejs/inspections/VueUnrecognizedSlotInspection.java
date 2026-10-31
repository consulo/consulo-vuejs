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
import consulo.xml.language.psi.XmlTag;
import org.jetbrains.vuejs.codeInsight.VueSlots;
import org.jetbrains.vuejs.codeInsight.refs.VueReferenceContributor;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * A slot the component doesn't have ({@code <template #footer>} for a component without {@code <slot name="footer">};
 * JetBrains: {@code VueUnrecognizedSlotInspection}, a PolySymbols inspection there). Components whose slots aren't
 * known (libraries) aren't checked.
 */
@ExtensionImpl
public class VueUnrecognizedSlotInspection extends VueInspectionBase {
    @Override
    public PsiElementVisitor buildVisitor(ProblemsHolder holder, boolean isOnTheFly, LocalInspectionToolSession session, Object state) {
        return new XmlElementVisitor() {
            @Override
            @RequiredReadAction
            public void visitXmlAttribute(XmlAttribute attribute) {
                XmlTag tag = attribute.getParent();
                if (tag == null || !(attribute.getContainingFile() instanceof VueFile)) {
                    return;
                }
                for (PsiReference reference : attribute.getReferences()) {
                    if (!(reference instanceof VueReferenceContributor.SlotReference)) {
                        continue;
                    }
                    Map<String, PsiElement> slots = VueSlots.getSlotsOrNull(tag);
                    if (slots != null && reference.resolve() == null) {
                        PsiElement name = attribute.getNameElement();
                        TextRange range = reference.getRangeInElement();
                        holder.newProblem(VueLocalize.vueInspectionMessageUnrecognizedSlot(reference.getCanonicalText()))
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
        return VueLocalize.vueInspectionDisplayNameUnrecognizedSlot();
    }
}
