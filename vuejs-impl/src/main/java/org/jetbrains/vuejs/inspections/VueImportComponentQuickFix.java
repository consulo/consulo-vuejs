// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.inspections;

import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.JSProperty;
import consulo.annotation.access.RequiredWriteAction;
import consulo.document.Document;
import consulo.language.ast.ASTNode;
import consulo.language.editor.inspection.LocalQuickFix;
import consulo.language.editor.inspection.ProblemDescriptor;
import consulo.language.psi.PsiDocumentManager;
import consulo.language.psi.PsiElement;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.util.io.FileUtil;
import consulo.virtualFileSystem.VirtualFile;
import consulo.vuejs.localize.VueLocalize;
import consulo.xml.language.psi.XmlDocument;
import consulo.xml.language.psi.XmlTag;
import consulo.xml.language.psi.XmlTokenType;
import org.jetbrains.vuejs.codeInsight.VueScripts;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jspecify.annotations.Nullable;

/**
 * Imports a component into the file (JetBrains: {@code VueImportComponentQuickFix}): {@code import X from './X.vue'} in
 * {@code <script setup>} (created when there's no script), or in {@code <script>} with {@code components: { X }}.
 */
public class VueImportComponentQuickFix implements LocalQuickFix {
    private final String myName;
    private final String myComponentPath;

    public VueImportComponentQuickFix(String name, VirtualFile componentFile) {
        myName = name;
        myComponentPath = componentFile.getPath();
    }

    @Override
    public LocalizeValue getName() {
        return VueLocalize.vueQuickfixImportComponentName(myName);
    }

    @Override
    @RequiredWriteAction
    public void applyFix(Project project, ProblemDescriptor descriptor) {
        PsiElement element = descriptor.getPsiElement();
        if (element == null || !(element.getContainingFile() instanceof VueFile vueFile)) {
            return;
        }
        Document document = PsiDocumentManager.getInstance(project).getDocument(vueFile);
        VirtualFile virtualFile = vueFile.getVirtualFile();
        XmlDocument xmlDocument = vueFile.getDocument();
        if (document == null || virtualFile == null || virtualFile.getParent() == null || xmlDocument == null) {
            return;
        }
        String relative = FileUtil.getRelativePath(virtualFile.getParent().getPath(), myComponentPath, '/');
        if (relative == null) {
            return;
        }
        String importStatement = "import " + myName + " from '" + (relative.startsWith(".") ? relative : "./" + relative) + "';";

        XmlTag setup = null;
        XmlTag script = null;
        for (XmlTag tag : PsiTreeUtil.getChildrenOfTypeAsList(xmlDocument, XmlTag.class)) {
            if ("script".equals(tag.getName())) {
                if (tag.getAttribute("setup") != null) {
                    setup = tag;
                }
                else {
                    script = tag;
                }
            }
        }
        if (setup != null) {
            document.insertString(getStartTagEnd(setup), "\n" + importStatement);
        }
        else if (script != null) {
            // from the bottom up: components first, then the import
            addToComponentsOption(script, document);
            document.insertString(getStartTagEnd(script), "\n" + importStatement);
        }
        else {
            document.insertString(0, "<script setup>\n" + importStatement + "\n</script>\n\n");
        }
        PsiDocumentManager.getInstance(project).commitDocument(document);
    }

    private void addToComponentsOption(XmlTag script, Document document) {
        for (PsiElement content : script.getChildren()) {
            JSObjectLiteralExpression options = VueScripts.findOptions(content);
            if (options == null) {
                continue;
            }
            for (JSProperty property : options.getProperties()) {
                if ("components".equals(property.getName()) && property.getValue() instanceof JSObjectLiteralExpression components) {
                    JSProperty[] existing = components.getProperties();
                    if (existing.length > 0) {
                        document.insertString(existing[existing.length - 1].getTextRange().getEndOffset(), ", " + myName);
                    }
                    else {
                        document.insertString(components.getTextRange().getStartOffset() + 1, " " + myName + " ");
                    }
                    return;
                }
            }
            document.insertString(options.getTextRange().getStartOffset() + 1, "\n  components: { " + myName + " },");
            return;
        }
    }

    private static int getStartTagEnd(XmlTag tag) {
        ASTNode end = tag.getNode().findChildByType(XmlTokenType.XML_TAG_END);
        return end != null ? end.getTextRange().getEndOffset() : tag.getTextRange().getStartOffset();
    }

    @Nullable
    String getComponentPath() {
        return myComponentPath;
    }
}
