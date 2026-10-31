package org.jetbrains.vuejs.inspections;

import com.intellij.lang.javascript.psi.JSElementVisitor;
import com.intellij.lang.javascript.psi.JSExpression;
import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.javascript.language.JavaScriptLanguage;
import consulo.language.Language;
import consulo.language.editor.inspection.LocalInspectionToolSession;
import consulo.language.editor.inspection.ProblemHighlightType;
import consulo.language.editor.inspection.ProblemsHolder;
import consulo.language.psi.PsiElementVisitor;
import consulo.language.psi.PsiReference;
import consulo.localize.LocalizeValue;
import consulo.vuejs.localize.VueLocalize;
import org.jetbrains.vuejs.lang.expr.psi.impl.VueJSFilterReferenceExpressionImpl;
import org.jspecify.annotations.Nullable;

/**
 * A filter of Vue 2 that isn't in the {@code filters} option (JetBrains reports it with its message
 * {@code vue.inspection.message.unresolved.filter} through the unresolved references of the template).
 */
@ExtensionImpl
public class VueUnresolvedFilterInspection extends VueInspectionBase {
    @Override
    public PsiElementVisitor buildVisitor(ProblemsHolder holder, boolean isOnTheFly, LocalInspectionToolSession session, Object state) {
        return new JSElementVisitor() {
            @Override
            @RequiredReadAction
            public void visitJSExpression(JSExpression node) {
                if (node instanceof VueJSFilterReferenceExpressionImpl filter) {
                    PsiReference reference = filter.getReference();
                    if (reference != null && reference.resolve() == null) {
                        holder.newProblem(VueLocalize.vueInspectionMessageUnresolvedFilter(filter.getText()))
                            .range(filter)
                            .highlightType(ProblemHighlightType.LIKE_UNKNOWN_SYMBOL)
                            .create();
                    }
                }
            }
        };
    }

    @Nullable
    @Override
    public Language getLanguage() {
        return JavaScriptLanguage.INSTANCE;
    }

    @Override
    public LocalizeValue getDisplayName() {
        return VueLocalize.vueInspectionDisplayNameUnresolvedFilter();
    }
}
