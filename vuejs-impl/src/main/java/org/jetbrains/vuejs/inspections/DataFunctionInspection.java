// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.vuejs.inspections;

import com.intellij.lang.javascript.psi.JSElementVisitor;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.JSProperty;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.access.RequiredWriteAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.document.Document;
import consulo.javascript.language.JavaScriptLanguage;
import consulo.language.Language;
import consulo.language.editor.inspection.LocalInspectionToolSession;
import consulo.language.editor.inspection.LocalQuickFix;
import consulo.language.editor.inspection.ProblemDescriptor;
import consulo.language.editor.inspection.ProblemsHolder;
import consulo.language.psi.PsiDocumentManager;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiElementVisitor;
import consulo.language.psi.PsiFile;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.vuejs.localize.VueLocalize;
import org.jetbrains.vuejs.codeInsight.VueScripts;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jspecify.annotations.Nullable;

/**
 * {@code data} of a component must be a function (JetBrains: {@code DataFunctionInspection}).
 */
@ExtensionImpl
public class DataFunctionInspection extends VueInspectionBase {
    @Override
    public PsiElementVisitor buildVisitor(ProblemsHolder holder, boolean isOnTheFly, LocalInspectionToolSession session, Object state) {
        return new JSElementVisitor() {
            @Override
            @RequiredReadAction
            public void visitJSProperty(JSProperty node) {
                JSExpression value = node.getValue();
                if (!"data".equals(node.getName()) || node instanceof JSFunction || value == null || value instanceof JSFunction
                    || value instanceof JSReferenceExpression || !isComponent(node)) {
                    return;
                }
                PsiElement name = node.getNameIdentifier();
                var problem = holder.newProblem(VueLocalize.vueInspectionMessageDataPropertyShouldBeFunction()).range(name != null ? name : node);
                if (value instanceof JSObjectLiteralExpression) {
                    problem = problem.withFix(new WrapWithFunctionFix());
                }
                problem.create();
            }
        };
    }

    @RequiredReadAction
    private static boolean isComponent(JSProperty property) {
        PsiFile file = property.getContainingFile();
        if (!(file instanceof VueFile vueFile) || !(property.getParent() instanceof JSObjectLiteralExpression options)) {
            return false;
        }
        for (PsiElement content : VueScripts.getScriptContents(vueFile)) {
            if (VueScripts.findOptions(content) == options) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    @Override
    public Language getLanguage() {
        return JavaScriptLanguage.INSTANCE;
    }

    @Override
    public LocalizeValue getDisplayName() {
        return VueLocalize.vueInspectionDisplayNameDataFunction();
    }

    /**
     * {@code data: { ... }} → {@code data() {return { ... }}} (JetBrains: {@code WrapWithFunctionFix}).
     */
    static class WrapWithFunctionFix implements LocalQuickFix {
        @Override
        public LocalizeValue getName() {
            return VueLocalize.vueQuickfixWrapWithFunctionText();
        }

        @Override
        @RequiredWriteAction
        public void applyFix(Project project, ProblemDescriptor descriptor) {
            PsiElement element = descriptor.getPsiElement();
            JSProperty property = element instanceof JSProperty p ? p : element != null && element.getParent() instanceof JSProperty p ? p : null;
            PsiFile file = property != null ? property.getContainingFile() : null;
            Document document = file != null ? PsiDocumentManager.getInstance(project).getDocument(file) : null;
            if (property == null || document == null || !(property.getValue() instanceof JSObjectLiteralExpression value)) {
                return;
            }
            document.replaceString(property.getTextRange().getStartOffset(), property.getTextRange().getEndOffset(),
                "data() {return " + value.getText() + "}");
            PsiDocumentManager.getInstance(project).commitDocument(document);
        }
    }
}
