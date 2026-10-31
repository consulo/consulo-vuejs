// Copyright 2000-2020 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.vuejs;

import java.util.List;
import java.util.Comparator;
import java.util.ArrayList;
import consulo.dataContext.DataContext;
import consulo.ide.action.CreateFileFromTemplateAction;
import consulo.ide.action.CreateFileFromTemplateDialog;
import consulo.language.psi.PsiDirectory;
import consulo.language.psi.scope.GlobalSearchScope;
import consulo.language.psi.search.FileTypeIndex;
import consulo.localize.LocalizeValue;
import consulo.project.Project;
import consulo.vuejs.icon.VueIconGroup;
import consulo.vuejs.localize.VueLocalize;
import org.jetbrains.vuejs.lang.html.VueFileType;

/**
 * New › Vue Component (JetBrains: {@code CreateVueSingleFileComponentAction}): a single-file component from the
 * Class API template (with a class component library), the Composition API or the Options API template.
 */
public class CreateVueSingleFileComponentAction extends CreateFileFromTemplateAction {
    public CreateVueSingleFileComponentAction() {
        super(VueLocalize.actionCreateVueSingleFileCompText(), VueLocalize.actionCreateVueSingleFileCompText(), VueIconGroup.vue());
    }

    @Override
    protected boolean isAvailable(DataContext dataContext) {
        Project project = dataContext.getData(Project.KEY);
        return super.isAvailable(dataContext) && project != null
            && FileTypeIndex.containsFileOfType(VueFileType.INSTANCE, GlobalSearchScope.projectScope(project));
    }

    @Override
    protected void buildDialog(Project project, PsiDirectory directory, CreateFileFromTemplateDialog.Builder builder) {
        builder.setTitle(VueLocalize.vueCreateSingleFileComponentActionDialogTitle(VueLocalize.actionCreateVueSingleFileCompText()));
        List<String> templates = new ArrayList<>();
        if (VueClassComponentLibraries.getLibrary(directory.getVirtualFile()) != null) {
            templates.add(VueCreateFromTemplateHandler.VUE_CLASS_API_TEMPLATE_NAME);
        }
        templates.add(VueCreateFromTemplateHandler.VUE_COMPOSITION_API_TEMPLATE_NAME);
        templates.add(VueCreateFromTemplateHandler.VUE_OPTIONS_API_TEMPLATE_NAME);
        // the recently used first (the list ends with the last used)
        List<String> recent = VueCreateFromTemplateHandler.getRecentTemplates(project);
        templates.sort(Comparator.comparingInt(name -> -recent.indexOf(name)));
        for (String template : templates) {
            builder.addKind(getKindName(template), VueIconGroup.vue(), template);
        }
    }

    @Override
    protected LocalizeValue getActionName(PsiDirectory directory, String newName, String templateName) {
        return VueLocalize.vueCreateSingleFileComponentActionName(newName);
    }

    private static LocalizeValue getKindName(String template) {
        return switch (template) {
            case VueCreateFromTemplateHandler.VUE_CLASS_API_TEMPLATE_NAME -> VueLocalize.vueCreateSingleFileComponentTemplateClassApi();
            case VueCreateFromTemplateHandler.VUE_COMPOSITION_API_TEMPLATE_NAME -> VueLocalize.vueCreateSingleFileComponentTemplateCompositionApi();
            default -> VueLocalize.vueCreateSingleFileComponentTemplateOptionsApi();
        };
    }
}
