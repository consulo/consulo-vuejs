// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.codeInsight;

import consulo.annotation.access.RequiredReadAction;
import consulo.module.content.ProjectRootManager;
import consulo.project.DumbService;
import consulo.application.util.CachedValueProvider;
import consulo.application.util.CachedValuesManager;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiManager;
import consulo.language.psi.PsiModificationTracker;
import consulo.language.psi.PsiNamedElement;
import consulo.language.psi.scope.GlobalSearchScope;
import consulo.language.psi.search.FilenameIndex;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.project.Project;
import consulo.virtualFileSystem.VirtualFile;
import consulo.virtualFileSystem.VirtualFileManager;
import org.jetbrains.vuejs.libraries.nuxt.NuxtDeclarations;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The auto-imports of Nuxt (JetBrains: the imports of {@code .nuxt/imports.d.ts} it reads through TypeScript), usable
 * without an import in the scripts and templates of a Nuxt project (a {@code nuxt.config.(ts|js)}):
 * <ul>
 * <li>the exports of {@code composables/} and {@code utils/} (also under {@code app/}),</li>
 * <li>the Vue and Nuxt APIs ({@code ref}, {@code computed}, {@code useFetch}, {@code navigateTo}, ...): implicit
 * declarations at {@code nuxt.config}.</li>
 * </ul>
 */
public final class NuxtAutoImports {
    private static final List<String> NUXT_CONFIG_NAMES = List.of("nuxt.config.ts", "nuxt.config.js");
    private static final List<String> AUTO_IMPORT_DIRECTORIES = List.of("composables", "utils", "app/composables", "app/utils");
    private static final Pattern EXPORT = Pattern.compile("export\\s+(?:async\\s+)?(?:function\\*?|const|let|var|class)\\s+([\\w$]+)");

    private static final List<String> APIS = List.of(
        // vue
        "ref", "reactive", "computed", "watch", "watchEffect", "readonly", "shallowRef", "shallowReactive", "toRef", "toRefs",
        "toRaw", "unref", "isRef", "isReactive", "markRaw", "triggerRef", "customRef", "effectScope", "nextTick", "provide",
        "inject", "h", "defineComponent", "defineAsyncComponent", "resolveComponent", "useAttrs", "useSlots", "useCssModule",
        "useId", "useTemplateRef", "onMounted", "onUnmounted", "onBeforeMount", "onBeforeUnmount", "onUpdated", "onBeforeUpdate",
        "onActivated", "onDeactivated", "onErrorCaptured", "onServerPrefetch",
        // nuxt
        "useState", "useFetch", "useLazyFetch", "useAsyncData", "useLazyAsyncData", "refreshNuxtData", "clearNuxtData",
        "navigateTo", "abortNavigation", "definePageMeta", "defineRouteRules", "useRoute", "useRouter", "useHead", "useSeoMeta",
        "useServerSeoMeta", "useRuntimeConfig", "useAppConfig", "useNuxtApp", "useNuxtData", "useCookie", "useError", "showError",
        "clearError", "createError", "useRequestHeaders", "useRequestEvent", "useRequestURL", "useRequestFetch", "useHydration",
        "useLoadingIndicator", "useRouteAnnouncer", "useResponseHeader", "reloadNuxtApp", "prerenderRoutes", "preloadComponents",
        "prefetchComponents", "preloadRouteComponents", "onBeforeRouteLeave", "onBeforeRouteUpdate", "onNuxtReady",
        "defineNuxtComponent", "defineNuxtPlugin", "defineNuxtRouteMiddleware", "addRouteMiddleware", "setPageLayout",
        "setResponseStatus", "callOnce", "updateAppConfig", "$fetch");

    private NuxtAutoImports() {
    }

    /**
     * The auto-imports by their names, empty outside of a Nuxt project.
     */
    @RequiredReadAction
    public static Map<String, PsiElement> getAutoImports(Project project) {
        // VFS structure: the generated .nuxt files; ProjectRootManager: the declarations entry of the module
        return CachedValuesManager.getManager(project).getCachedValue(project,
            () -> CachedValueProvider.Result.create(compute(project), PsiModificationTracker.MODIFICATION_COUNT,
                VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS, ProjectRootManager.getInstance(project)));
    }

    @RequiredReadAction
    private static Map<String, PsiElement> compute(Project project) {
        if (DumbService.isDumb(project)) {
            // the cache depends on MODIFICATION_COUNT, which changes when the indexing ends
            return Map.of();
        }
        Map<String, PsiElement> result = new LinkedHashMap<>();
        PsiManager psiManager = PsiManager.getInstance(project);
        for (String configName : NUXT_CONFIG_NAMES) {
            for (VirtualFile config : FilenameIndex.getVirtualFilesByName(project, configName, GlobalSearchScope.projectScope(project))) {
                VirtualFile root = config.getParent();
                PsiFile configFile = psiManager.findFile(config);
                if (root == null || configFile == null || NuxtDeclarations.isGeneratedDeclarationsUsed(project, root)) {
                    // the declarations generated by Nuxt answer through the libraries of the module
                    continue;
                }
                for (String directoryName : AUTO_IMPORT_DIRECTORIES) {
                    VirtualFile directory = root.findFileByRelativePath(directoryName);
                    VirtualFile[] children = directory != null && directory.isDirectory() ? directory.getChildren() : null;
                    if (children == null) {
                        continue;
                    }
                    for (VirtualFile child : children) {
                        PsiFile file = !child.isDirectory() && ("ts".equals(child.getExtension()) || "js".equals(child.getExtension()))
                            ? psiManager.findFile(child)
                            : null;
                        if (file != null) {
                            collectExports(file, result);
                        }
                    }
                }
                for (String api : APIS) {
                    result.putIfAbsent(api, new VueImplicitElement(api, configFile));
                }
            }
        }
        return result;
    }

    @RequiredReadAction
    private static void collectExports(PsiFile file, Map<String, PsiElement> result) {
        Matcher matcher = EXPORT.matcher(file.getText());
        while (matcher.find()) {
            String name = matcher.group(1);
            PsiElement declaration = findDeclaration(file, name);
            result.putIfAbsent(name, declaration != null ? declaration : new VueImplicitElement(name, file));
        }
    }

    @Nullable
    @RequiredReadAction
    private static PsiElement findDeclaration(PsiFile file, String name) {
        for (PsiNamedElement element : PsiTreeUtil.findChildrenOfType(file, PsiNamedElement.class)) {
            if (name.equals(element.getName())) {
                return element;
            }
        }
        return null;
    }
}
