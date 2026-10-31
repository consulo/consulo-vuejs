// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.inspections;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.language.Language;
import consulo.language.ast.ASTNode;
import consulo.language.editor.inspection.LocalInspectionToolSession;
import consulo.language.editor.inspection.ProblemHighlightType;
import consulo.language.editor.inspection.ProblemsHolder;
import consulo.language.psi.PsiElementVisitor;
import consulo.language.psi.scope.GlobalSearchScope;
import consulo.language.psi.search.FilenameIndex;
import consulo.localize.LocalizeValue;
import consulo.virtualFileSystem.VirtualFile;
import consulo.vuejs.localize.VueLocalize;
import consulo.xml.language.psi.XmlElementVisitor;
import consulo.xml.language.psi.XmlTag;
import consulo.xml.language.psi.XmlTokenType;
import org.jetbrains.vuejs.codeInsight.VueUtil;
import org.jetbrains.vuejs.codeInsight.tags.VueElementDescriptor;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jspecify.annotations.Nullable;

import java.util.Collection;

/**
 * A tag of a component of the project the file doesn't import ({@code <MyButton>} with a {@code MyButton.vue} /
 * {@code my-button.vue} somewhere, but no import / registration; JetBrains: {@code VueMissingComponentImportInspection},
 * which knows the components by its index).
 */
@ExtensionImpl
public class VueMissingComponentImportInspection extends VueInspectionBase {
    @Override
    public PsiElementVisitor buildVisitor(ProblemsHolder holder, boolean isOnTheFly, LocalInspectionToolSession session, Object state) {
        return new XmlElementVisitor() {
            @Override
            @RequiredReadAction
            public void visitXmlTag(XmlTag tag) {
                String tagName = tag.getName();
                if (!(tag.getContainingFile() instanceof VueFile vueFile) || tag.getParentTag() == null
                    || !(Character.isUpperCase(tagName.charAt(0)) || tagName.indexOf('-') > 0)
                    || tag.getDescriptor() instanceof VueElementDescriptor) {
                    return;
                }
                String componentName = tagName.indexOf('-') > 0 ? VueUtil.toAsset(tagName, true) : tagName;
                VirtualFile componentFile = findComponentFile(vueFile, componentName);
                ASTNode name = tag.getNode().findChildByType(XmlTokenType.XML_NAME);
                if (componentFile == null || name == null) {
                    return;
                }
                holder.newProblem(VueLocalize.vueInspectionMessageMissingComponentImport(tagName))
                    .range(name.getPsi())
                    .highlightType(ProblemHighlightType.GENERIC_ERROR_OR_WARNING)
                    .withFix(new VueImportComponentQuickFix(componentName, componentFile))
                    .create();
            }
        };
    }

    @Nullable
    @RequiredReadAction
    private static VirtualFile findComponentFile(VueFile vueFile, String componentName) {
        GlobalSearchScope scope = GlobalSearchScope.projectScope(vueFile.getProject());
        for (String fileName : new String[]{componentName + ".vue", VueUtil.fromAsset(componentName) + ".vue"}) {
            Collection<VirtualFile> files = FilenameIndex.getVirtualFilesByName(vueFile.getProject(), fileName, scope);
            for (VirtualFile file : files) {
                if (!file.equals(vueFile.getOriginalFile().getVirtualFile())) {
                    return file;
                }
            }
        }
        return null;
    }

    @Nullable
    @Override
    public Language getLanguage() {
        return null;
    }

    @Override
    public LocalizeValue getDisplayName() {
        return VueLocalize.vueInspectionDisplayNameMissingComponentImport();
    }
}
