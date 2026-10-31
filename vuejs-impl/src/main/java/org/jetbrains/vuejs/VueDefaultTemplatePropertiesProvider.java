// Copyright 2000-2023 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.fileTemplate.DefaultTemplatePropertiesProvider;
import consulo.language.psi.PsiDirectory;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiManager;
import consulo.language.psi.scope.GlobalSearchScope;
import consulo.language.psi.search.FileTypeIndex;
import consulo.project.Project;
import consulo.virtualFileSystem.VirtualFile;
import org.jetbrains.vuejs.lang.html.VueFileType;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The variables of the single-file component templates (JetBrains: {@code VueDefaultTemplatePropertiesProvider}):
 * {@code SCRIPT_SETUP_ATTR}, {@code SCRIPT_LANG_ATTR} ({@code lang="ts"} in a TypeScript project: a
 * {@code tsconfig.json} above the directory), {@code USE_DEFINE_COMPONENT}, {@code STYLE_LANG_ATTR} (the most used
 * {@code <style lang>} of the project's components; JetBrains reads its index of the styles), {@code CLASS_COMPONENT_LIB}
 * / {@code CLASS_COMPONENT_DECORATOR} of the Class API template.
 */
@ExtensionImpl
public class VueDefaultTemplatePropertiesProvider implements DefaultTemplatePropertiesProvider {
    private static final Pattern STYLE_LANG = Pattern.compile("<style[^>]*\\slang\\s*=\\s*[\"']([\\w-]+)[\"']");

    @Override
    @RequiredReadAction
    public void fillProperties(PsiDirectory directory, Map<String, Object> props) {
        Project project = directory.getProject();
        if (!FileTypeIndex.containsFileOfType(VueFileType.INSTANCE, GlobalSearchScope.projectScope(project))
            && !hasVueDependency(directory.getVirtualFile())) {
            return;
        }
        props.put("SCRIPT_SETUP_ATTR", "setup");
        if (isTypeScriptProjectDirectory(directory.getVirtualFile())) {
            props.put("SCRIPT_LANG_ATTR", " lang=\"ts\"");
            props.put("USE_DEFINE_COMPONENT", true);
        }
        String classComponentLibrary = VueClassComponentLibraries.getLibrary(directory.getVirtualFile());
        props.put("CLASS_COMPONENT_LIB", classComponentLibrary != null ? classComponentLibrary : VueClassComponentLibraries.VUE_CLASS_COMPONENT);
        props.put("CLASS_COMPONENT_DECORATOR", VueClassComponentLibraries.getDecoratorName(directory.getVirtualFile()));
        String styleLang = getDefaultVueStyleLang(project);
        if (styleLang != null) {
            props.put("STYLE_LANG_ATTR", " lang=\"" + styleLang + "\"");
        }
    }

    private static boolean isTypeScriptProjectDirectory(VirtualFile directory) {
        for (VirtualFile current = directory; current != null; current = current.getParent()) {
            if (current.findChild("tsconfig.json") != null) {
                return true;
            }
            if (current.findChild("package.json") != null) {
                return false;
            }
        }
        return false;
    }

    private static boolean hasVueDependency(VirtualFile directory) {
        for (VirtualFile current = directory; current != null; current = current.getParent()) {
            if (current.findFileByRelativePath("node_modules/vue") != null) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    @RequiredReadAction
    private static String getDefaultVueStyleLang(Project project) {
        Map<String, Integer> counts = new HashMap<>();
        PsiManager psiManager = PsiManager.getInstance(project);
        for (VirtualFile file : FileTypeIndex.getFiles(VueFileType.INSTANCE, GlobalSearchScope.projectScope(project))) {
            PsiFile psiFile = psiManager.findFile(file);
            if (psiFile == null) {
                continue;
            }
            Matcher matcher = STYLE_LANG.matcher(psiFile.getText());
            if (matcher.find()) {
                counts.merge(matcher.group(1), 1, Integer::sum);
            }
        }
        return counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
    }
}
