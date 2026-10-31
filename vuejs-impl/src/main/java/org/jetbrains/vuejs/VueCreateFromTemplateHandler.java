// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.vuejs;

import java.util.List;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import consulo.language.util.IncorrectOperationException;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiDirectory;
import consulo.project.ProjectPropertiesComponent;
import consulo.project.Project;
import consulo.annotation.component.ExtensionImpl;
import consulo.fileTemplate.CreateFromTemplateHandler;
import consulo.fileTemplate.FileTemplate;

import java.util.Map;
import java.util.Set;

/**
 * The single-file component templates (JetBrains: {@code VueCreateFromTemplateHandler}): the class name of the Class
 * API template, the recently used templates (offered first by {@link CreateVueSingleFileComponentAction}).
 */
@ExtensionImpl
public class VueCreateFromTemplateHandler implements CreateFromTemplateHandler {
    public static final String VUE_COMPOSITION_API_TEMPLATE_NAME = "Vue Composition API Component";
    public static final String VUE_OPTIONS_API_TEMPLATE_NAME = "Vue Options API Component";
    public static final String VUE_CLASS_API_TEMPLATE_NAME = "Vue Class API Component";

    static final String VUE_RECENT_TEMPLATES = "vue.recent.templates";

    private static final Set<String> TEMPLATES = Set.of(VUE_COMPOSITION_API_TEMPLATE_NAME, VUE_OPTIONS_API_TEMPLATE_NAME, VUE_CLASS_API_TEMPLATE_NAME);

    @Override
    public boolean handlesTemplate(FileTemplate template) {
        return "vue".equals(template.getExtension()) && TEMPLATES.contains(template.getName());
    }

    @Override
    public void prepareProperties(Map<String, Object> props) {
        Object name = props.get(FileTemplate.ATTRIBUTE_NAME);
        if (name instanceof String componentName) {
            // the class name of the Class API template: JetBrains replaces the characters invalid in an identifier at
            // the first two positions
            props.put("COMPONENT_NAME", toClassName(componentName));
        }
    }

    static String toClassName(String name) {
        char[] chars = name.toCharArray();
        for (int index = 0; index < chars.length && index < 2; index++) {
            if (index == 0 ? !Character.isJavaIdentifierStart(chars[index]) : !Character.isJavaIdentifierPart(chars[index])) {
                chars[index] = '_';
            }
        }
        return new String(chars);
    }

    @Override
    public PsiElement createFromTemplate(Project project, PsiDirectory directory, String fileName, FileTemplate template, String templateText,
                                         Map<String, Object> props) throws IncorrectOperationException {
        // the last used template at the end
        ProjectPropertiesComponent properties = ProjectPropertiesComponent.getInstance(project);
        List<String> recent = new ArrayList<>(getRecentTemplates(project));
        recent.remove(template.getName());
        recent.add(template.getName());
        properties.setValues(VUE_RECENT_TEMPLATES, recent.toArray(String[]::new));
        return CreateFromTemplateHandler.super.createFromTemplate(project, directory, fileName, template, templateText, props);
    }

    static List<String> getRecentTemplates(Project project) {
        @Nullable String[] values = ProjectPropertiesComponent.getInstance(project).getValues(VUE_RECENT_TEMPLATES);
        List<String> result = new ArrayList<>();
        if (values != null) {
            for (String value : values) {
                if (value != null) {
                    result.add(value);
                }
            }
        }
        return result;
    }
}
