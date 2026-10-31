// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.vuejs.inspections;

import consulo.project.Project;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiDocumentManager;
import consulo.language.editor.inspection.ProblemDescriptor;
import consulo.language.editor.inspection.LocalQuickFix;
import consulo.document.Document;
import consulo.annotation.access.RequiredWriteAction;
import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.language.Language;
import consulo.language.ast.ASTNode;
import consulo.language.editor.inspection.LocalInspectionToolSession;
import consulo.language.editor.inspection.ProblemsHolder;
import consulo.language.psi.PsiElementVisitor;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.localize.LocalizeValue;
import consulo.vuejs.localize.VueLocalize;
import consulo.xml.language.psi.XmlDocument;
import consulo.xml.language.psi.XmlElementVisitor;
import consulo.xml.language.psi.XmlTag;
import consulo.xml.language.psi.XmlTokenType;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jspecify.annotations.Nullable;

/**
 * A second top-level {@code <template>}, {@code <script>} or {@code <script setup>} (JetBrains:
 * {@code DuplicateTagInspection}, with its {@code RemoveTagIntentionFix}).
 */
@ExtensionImpl
public class DuplicateTagInspection extends VueInspectionBase {
    @Override
    public PsiElementVisitor buildVisitor(ProblemsHolder holder, boolean isOnTheFly, LocalInspectionToolSession session, Object state) {
        return new XmlElementVisitor() {
            @Override
            @RequiredReadAction
            public void visitXmlTag(XmlTag tag) {
                boolean templateTag = "template".equals(tag.getName());
                boolean scriptTag = "script".equals(tag.getName());
                if ((!templateTag && !scriptTag) || !(tag.getContainingFile() instanceof VueFile) || !(tag.getParent() instanceof XmlDocument document)) {
                    return;
                }
                boolean scriptSetup = isScriptSetup(tag);
                for (XmlTag other : PsiTreeUtil.getChildrenOfTypeAsList(document, XmlTag.class)) {
                    if (other != tag && other.getName().equals(tag.getName()) && (templateTag || isScriptSetup(other) == scriptSetup)) {
                        ASTNode name = tag.getNode().findChildByType(XmlTokenType.XML_NAME);
                        holder.newProblem(VueLocalize.vueInspectionMessageDuplicateTag(tag.getName()))
                            .range(name != null ? name.getPsi() : tag)
                            .withFix(new RemoveTagFix(tag.getName()))
                            .create();
                        return;
                    }
                }
            }
        };
    }

    private static boolean isScriptSetup(XmlTag tag) {
        return tag.getAttribute("setup") != null;
    }

    @Nullable
    @Override
    public Language getLanguage() {
        return null;
    }

    @Override
    public LocalizeValue getDisplayName() {
        return VueLocalize.vueInspectionDisplayNameDuplicateTag();
    }

    /**
     * Deletes the duplicated tag (JetBrains: {@code RemoveTagIntentionFix}).
     */
    static class RemoveTagFix implements LocalQuickFix {
        private final String myTagName;

        RemoveTagFix(String tagName) {
            myTagName = tagName;
        }

        @Override
        public LocalizeValue getName() {
            return VueLocalize.vueQuickfixRemoveTagText(myTagName);
        }

        @Override
        @RequiredWriteAction
        public void applyFix(Project project, ProblemDescriptor descriptor) {
            XmlTag tag = PsiTreeUtil.getParentOfType(descriptor.getPsiElement(), XmlTag.class, false);
            PsiFile file = tag != null ? tag.getContainingFile() : null;
            Document document = file != null ? PsiDocumentManager.getInstance(project).getDocument(file) : null;
            if (tag == null || document == null) {
                return;
            }
            int start = tag.getTextRange().getStartOffset();
            int end = tag.getTextRange().getEndOffset();
            // with the line break after the tag
            CharSequence text = document.getCharsSequence();
            if (end < text.length() && text.charAt(end) == '\n') {
                end++;
            }
            document.deleteString(start, end);
            PsiDocumentManager.getInstance(project).commitDocument(document);
        }
    }
}
