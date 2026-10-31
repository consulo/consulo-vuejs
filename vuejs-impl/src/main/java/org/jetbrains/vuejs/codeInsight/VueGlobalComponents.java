// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.codeInsight;

import java.util.regex.Pattern;
import java.util.regex.Matcher;
import consulo.virtualFileSystem.VirtualFileManager;
import consulo.util.lang.StringUtil;
import com.intellij.lang.javascript.psi.JSProperty;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.JSArrayLiteralExpression;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSLiteralExpression;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import consulo.annotation.access.RequiredReadAction;
import consulo.project.DumbService;
import consulo.application.util.CachedValueProvider;
import consulo.application.util.CachedValuesManager;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiManager;
import consulo.language.psi.PsiModificationTracker;
import consulo.language.psi.scope.GlobalSearchScope;
import consulo.language.psi.search.FilenameIndex;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.project.Project;
import consulo.virtualFileSystem.VirtualFile;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jetbrains.vuejs.index.VueGlobalRegistrationsIndex;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The components of a project usable in every template (JetBrains: the global components of {@code VueGlobalImpl} and
 * the components of {@code NuxtApplication}):
 * <ul>
 * <li>the global registrations {@code app.component('MyButton', MyButton)} / {@code Vue.component('my-button', ...)},</li>
 * <li>the auto-imported components of Nuxt: the {@code .vue} files of {@code components/} (or {@code app/components/})
 * next to a {@code nuxt.config.(js|ts)}, named by their path ({@code components/base/Button.vue} is
 * {@code BaseButton}, also {@code LazyBaseButton}).</li>
 * </ul>
 */
public final class VueGlobalComponents {
    private static final List<String> NUXT_CONFIG_NAMES = List.of("nuxt.config.ts", "nuxt.config.js");
    private static final List<String> NUXT_COMPONENT_DIRECTORIES = List.of("components", "app/components");
    private static final String LAZY_PREFIX = "Lazy";

    private VueGlobalComponents() {
    }

    /**
     * @param components the global components by their names: the registration's second argument, or the {@code .vue} file
     * @param directives the global directives ({@code app.directive('focus', ...)}) by their names
     */
    public record Globals(Map<String, PsiElement> components, Map<String, PsiElement> directives) {
    }

    /**
     * The global components by their names: the registration's second argument, or the {@code .vue} file.
     */
    @RequiredReadAction
    public static Map<String, PsiElement> getComponents(Project project) {
        return getGlobals(project).components();
    }

    @RequiredReadAction
    public static Globals getGlobals(Project project) {
        return CachedValuesManager.getManager(project).getCachedValue(project, () -> {
            // MODIFICATION_COUNT: the registrations and nuxt.config; it also changes when the indexing ends.
            // VFS structure + the generated .nuxt/components.d.ts files read: the Nuxt components
            List<Object> dependencies = new ArrayList<>(List.of(PsiModificationTracker.MODIFICATION_COUNT, VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS));
            Globals globals = compute(project, dependencies);
            return CachedValueProvider.Result.create(globals, dependencies.toArray());
        });
    }

    @RequiredReadAction
    private static Globals compute(Project project, List<Object> dependencies) {
        if (DumbService.isDumb(project)) {
            return new Globals(Map.of(), Map.of());
        }
        Map<String, PsiElement> components = new LinkedHashMap<>();
        Map<String, PsiElement> directives = new LinkedHashMap<>();
        collectRegistrations(project, components, directives);
        collectNuxtComponents(project, components, dependencies);
        return new Globals(components, directives);
    }

    /**
     * The registrations come from {@link VueGlobalRegistrationsIndex}: only the files registering something are loaded.
     */
    @RequiredReadAction
    private static void collectRegistrations(Project project, Map<String, PsiElement> result, Map<String, PsiElement> directives) {
        PsiManager psiManager = PsiManager.getInstance(project);
        GlobalSearchScope scope = GlobalSearchScope.projectScope(project);
        VueGlobalRegistrationsIndex.processRegistrations(project, VueGlobalRegistrationsIndex.COMPONENT, scope,
            (name, file, offset) -> addRegistration(psiManager, name, file, offset, result));
        VueGlobalRegistrationsIndex.processRegistrations(project, VueGlobalRegistrationsIndex.DIRECTIVE, scope,
            (name, file, offset) -> addRegistration(psiManager, name, file, offset, directives));
    }

    /**
     * The second argument of the call registering {@code name} at {@code offset} (skipped when the index is behind the
     * file).
     */
    @RequiredReadAction
    private static void addRegistration(PsiManager psiManager, String name, VirtualFile file, int offset, Map<String, PsiElement> result) {
        PsiFile psiFile = psiManager.findFile(file);
        JSCallExpression call = psiFile != null ? findCallAt(psiFile, offset) : null;
        JSExpression[] arguments = call != null ? call.getArguments() : JSExpression.EMPTY_ARRAY;
        if (arguments.length >= 2 && arguments[0] instanceof JSLiteralExpression literal && name.equals(literal.getStringValue())) {
            result.putIfAbsent(name, arguments[1]);
        }
    }

    @Nullable
    @RequiredReadAction
    private static JSCallExpression findCallAt(PsiFile file, int offset) {
        PsiElement element = file.findElementAt(offset);
        return element != null ? PsiTreeUtil.getParentOfType(element, JSCallExpression.class) : null;
    }

    /**
     * The components of a Nuxt application: the list generated by Nuxt ({@code .nuxt/components.d.ts}) when present,
     * else the directories of the {@code components} option of {@code nuxt.config} (JetBrains: {@code NuxtComponentProvider}
     * / {@code NuxtConfigImpl}).
     */
    @RequiredReadAction
    private static void collectNuxtComponents(Project project, Map<String, PsiElement> result, List<Object> dependencies) {
        PsiManager psiManager = PsiManager.getInstance(project);
        for (String configName : NUXT_CONFIG_NAMES) {
            for (VirtualFile config : FilenameIndex.getVirtualFilesByName(project, configName, GlobalSearchScope.projectScope(project))) {
                VirtualFile root = config.getParent();
                if (root == null) {
                    continue;
                }
                VirtualFile generated = root.findFileByRelativePath(NUXT_OUTPUT_FOLDER + "/" + NUXT_COMPONENTS_DEFS);
                if (generated != null) {
                    dependencies.add(generated);
                    if (collectGeneratedComponents(psiManager, generated, result)) {
                        continue;
                    }
                }
                PsiFile configFile = psiManager.findFile(config);
                for (NuxtComponentsDirectory directory : getComponentsDirectories(configFile, root)) {
                    VirtualFile file = directory.directory();
                    List<String> prefix = new ArrayList<>();
                    if (!directory.prefix().isEmpty()) {
                        prefix.add(VueUtil.toAsset(directory.prefix(), true));
                    }
                    collectNuxtComponents(psiManager, file, prefix, directory.pathPrefix(), result);
                }
            }
        }
    }

    private static final String NUXT_OUTPUT_FOLDER = ".nuxt";
    private static final String NUXT_COMPONENTS_DEFS = "components.d.ts";
    /**
     * {@code 'MyButton': typeof import("../components/MyButton.vue")['default']} /
     * {@code export const MyButton: typeof import(...)}.
     */
    private static final Pattern GENERATED_COMPONENT =
        Pattern.compile("['\"]?([A-Za-z_$][\\w$]*)['\"]?\\s*:\\s*typeof\\s+import\\(\\s*['\"]([^'\"]+)['\"]\\s*\\)");

    /**
     * @return {@code false} when the generated list holds no component (not generated yet)
     */
    @RequiredReadAction
    private static boolean collectGeneratedComponents(PsiManager psiManager, VirtualFile generated, Map<String, PsiElement> result) {
        VirtualFile directory = generated.getParent();
        if (directory == null) {
            return false;
        }
        String text;
        try {
            text = new String(generated.contentsToByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        }
        catch (java.io.IOException e) {
            return false;
        }
        boolean found = false;
        Matcher matcher = GENERATED_COMPONENT.matcher(text);
        while (matcher.find()) {
            VirtualFile target = directory.findFileByRelativePath(matcher.group(2));
            if (target != null && psiManager.findFile(target) instanceof VueFile vueFile) {
                result.putIfAbsent(matcher.group(1), vueFile);
                found = true;
            }
        }
        return found;
    }

    /**
     * A directory of components: {@code prefix} before the names, the subdirectories in the names for
     * {@code pathPrefix}.
     */
    private record NuxtComponentsDirectory(VirtualFile directory, String prefix, boolean pathPrefix) {
    }

    /**
     * The {@code components} option: {@code true}, {@code ['~/components', { path: '~/ui', prefix: 'Ui', pathPrefix: false }]}
     * or {@code { dirs: [...] }}; {@code ~/components} (with {@code pathPrefix}, Nuxt 3) without the option.
     */
    @RequiredReadAction
    static List<NuxtComponentsDirectory> getComponentsDirectories(@Nullable PsiFile configFile, VirtualFile root) {
        List<NuxtComponentsDirectory> result = new ArrayList<>();
        JSObjectLiteralExpression config = configFile != null ? VueScripts.findOptions(configFile) : null;
        JSProperty components = config != null ? findProperty(config, "components") : null;
        JSExpression value = components != null ? components.getValue() : null;
        if (value instanceof JSObjectLiteralExpression object) {
            JSProperty dirs = findProperty(object, "dirs");
            value = dirs != null ? dirs.getValue() : null;
        }
        if (value instanceof JSArrayLiteralExpression array) {
            for (JSExpression item : array.getExpressions()) {
                String path = null;
                String prefix = "";
                boolean pathPrefix = true;
                if (item instanceof JSLiteralExpression literal && literal.isQuotedLiteral()) {
                    path = literal.getStringValue();
                }
                else if (item instanceof JSObjectLiteralExpression object) {
                    path = getString(object, "path");
                    prefix = StringUtil.notNullize(getString(object, "prefix"));
                    JSProperty pathPrefixProperty = findProperty(object, "pathPrefix");
                    JSExpression pathPrefixValue = pathPrefixProperty != null ? pathPrefixProperty.getValue() : null;
                    pathPrefix = pathPrefixValue == null || !"false".equals(pathPrefixValue.getText());
                }
                VirtualFile directory = path != null ? resolveNuxtPath(root, path) : null;
                if (directory != null && directory.isDirectory()) {
                    result.add(new NuxtComponentsDirectory(directory, prefix, pathPrefix));
                }
            }
            return result;
        }
        if (value instanceof JSLiteralExpression literal && "false".equals(literal.getText())) {
            return result;
        }
        for (String directoryName : NUXT_COMPONENT_DIRECTORIES) {
            VirtualFile directory = root.findFileByRelativePath(directoryName);
            if (directory != null && directory.isDirectory()) {
                result.add(new NuxtComponentsDirectory(directory, "", true));
            }
        }
        return result;
    }

    @Nullable
    @RequiredReadAction
    private static JSProperty findProperty(JSObjectLiteralExpression object, String name) {
        for (JSProperty property : object.getProperties()) {
            if (name.equals(property.getName())) {
                return property;
            }
        }
        return null;
    }

    @Nullable
    @RequiredReadAction
    private static String getString(JSObjectLiteralExpression object, String name) {
        JSProperty property = findProperty(object, name);
        return property != null && property.getValue() instanceof JSLiteralExpression literal && literal.isQuotedLiteral()
            ? literal.getStringValue()
            : null;
    }

    /**
     * {@code ~/x} / {@code @/x}: the source directory ({@code app/} when present); {@code ~~/x} / {@code @@/x} and
     * relative paths: the root.
     */
    @Nullable
    private static VirtualFile resolveNuxtPath(VirtualFile root, String path) {
        String trimmed = StringUtil.trimEnd(path, "/");
        if (trimmed.startsWith("~~/") || trimmed.startsWith("@@/")) {
            return root.findFileByRelativePath(trimmed.substring(3));
        }
        if (trimmed.startsWith("~/") || trimmed.startsWith("@/")) {
            VirtualFile app = root.findChild("app");
            VirtualFile source = app != null && app.isDirectory() ? app : root;
            return source.findFileByRelativePath(trimmed.substring(2));
        }
        return root.findFileByRelativePath(StringUtil.trimStart(trimmed, "./"));
    }

    @RequiredReadAction
    private static void collectNuxtComponents(PsiManager psiManager, VirtualFile directory, List<String> prefix, boolean pathPrefix,
                                              Map<String, PsiElement> result) {
        VirtualFile[] children = directory.getChildren();
        if (children == null) {
            return;
        }
        for (VirtualFile child : children) {
            if (child.isDirectory()) {
                List<String> childPrefix = new ArrayList<>(prefix);
                if (pathPrefix) {
                    childPrefix.add(VueUtil.toAsset(child.getName(), true));
                }
                collectNuxtComponents(psiManager, child, childPrefix, pathPrefix, result);
            }
            else if ("vue".equals(child.getExtension()) && psiManager.findFile(child) instanceof VueFile vueFile) {
                String name = getNuxtComponentName(prefix, child.getNameWithoutExtension());
                if (!name.isEmpty()) {
                    result.putIfAbsent(name, vueFile);
                    result.putIfAbsent(LAZY_PREFIX + name, vueFile);
                }
            }
        }
    }

    /**
     * Nuxt's {@code resolveComponentName}: the directories and the file name in PascalCase, without the trailing
     * directories the file name starts with ({@code base/BaseButton.vue} is {@code BaseButton}, {@code base/foo/Button.vue}
     * is {@code BaseFooButton}); {@code index.vue} is named by its directories.
     */
    static String getNuxtComponentName(List<String> prefix, String fileName) {
        String file = fileName.equals("index") ? "" : VueUtil.toAsset(fileName, true);
        List<String> segments = new ArrayList<>(prefix);
        String lowerFile = file.toLowerCase();
        StringBuilder suffix = new StringBuilder();
        for (int index = segments.size() - 1; index >= 0; index--) {
            suffix.insert(0, segments.get(index).toLowerCase());
            if (!lowerFile.isEmpty() && lowerFile.startsWith(suffix.toString())) {
                segments = new ArrayList<>(segments.subList(0, index));
            }
        }
        return String.join("", segments) + file;
    }
}
