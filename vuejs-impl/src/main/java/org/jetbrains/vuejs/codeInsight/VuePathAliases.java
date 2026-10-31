package org.jetbrains.vuejs.codeInsight;

import consulo.annotation.access.RequiredReadAction;
import consulo.application.util.CachedValue;
import consulo.application.util.CachedValueProvider;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiManager;
import consulo.language.psi.util.LanguageCachedValueUtil;
import consulo.util.dataholder.Key;
import consulo.virtualFileSystem.VirtualFile;
import org.jetbrains.vuejs.util.JsonLite;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The module specifiers with path aliases of Vue projects (JetBrains resolves them through the webpack / Vite /
 * tsconfig aliases of the JavaScript plugin and {@code NuxtFileReferenceHelper}):
 * <ol>
 * <li>{@code compilerOptions.paths} of the nearest {@code tsconfig.json} / {@code jsconfig.json} (following
 * {@code extends}, like the {@code ./.nuxt/tsconfig.json} of Nuxt), relative to {@code baseUrl};</li>
 * <li>the aliases of Nuxt next to a {@code nuxt.config.(ts|js)}: {@code ~} / {@code @} the source directory
 * ({@code app/} when present, Nuxt 4), {@code ~~} / {@code @@} the root;</li>
 * <li>{@code @} as {@code src/} next to the nearest {@code package.json} (create-vue, Vue CLI).</li>
 * </ol>
 */
public final class VuePathAliases {
    private static final List<String> CONFIG_NAMES = List.of("tsconfig.json", "jsconfig.json");
    private static final List<String> NUXT_CONFIG_NAMES = List.of("nuxt.config.ts", "nuxt.config.js");
    private static final Key<CachedValue<Map<String, List<VirtualFile>>>> PATHS_KEY = Key.create("VuePathAliases.PATHS");

    private VuePathAliases() {
    }

    /**
     * The files / directories an aliased specifier ({@code @/components/X.vue}) may denote, best first, without trying
     * extensions; empty for a specifier without an alias.
     */
    @RequiredReadAction
    public static List<VirtualFile> resolve(PsiManager psiManager, VirtualFile directory, String specifier) {
        List<VirtualFile> result = new ArrayList<>();
        for (VirtualFile current = directory; current != null; current = current.getParent()) {
            for (String configName : CONFIG_NAMES) {
                VirtualFile config = current.findChild(configName);
                PsiFile configFile = config != null ? psiManager.findFile(config) : null;
                if (configFile != null) {
                    resolvePaths(getPaths(configFile), specifier, result);
                    if (!result.isEmpty()) {
                        return result;
                    }
                }
            }
            for (String nuxtConfig : NUXT_CONFIG_NAMES) {
                if (current.findChild(nuxtConfig) != null) {
                    VirtualFile app = current.findChild("app");
                    VirtualFile source = app != null && app.isDirectory() ? app : current;
                    addAliased(specifier, "~~/", current, result);
                    addAliased(specifier, "@@/", current, result);
                    addAliased(specifier, "~/", source, result);
                    addAliased(specifier, "@/", source, result);
                    return result;
                }
            }
            if (current.findChild("package.json") != null) {
                VirtualFile src = current.findChild("src");
                if (src != null && src.isDirectory()) {
                    addAliased(specifier, "@/", src, result);
                }
                return result;
            }
        }
        return result;
    }

    private static void addAliased(String specifier, String alias, VirtualFile target, List<VirtualFile> result) {
        if (specifier.startsWith(alias)) {
            VirtualFile file = target.findFileByRelativePath(specifier.substring(alias.length()));
            if (file != null) {
                result.add(file);
            }
        }
    }

    private static void resolvePaths(Map<String, List<VirtualFile>> paths, String specifier, List<VirtualFile> result) {
        for (Map.Entry<String, List<VirtualFile>> entry : paths.entrySet()) {
            String pattern = entry.getKey();
            String rest;
            if (pattern.endsWith("*")) {
                String prefix = pattern.substring(0, pattern.length() - 1);
                if (!specifier.startsWith(prefix)) {
                    continue;
                }
                rest = specifier.substring(prefix.length());
            }
            else if (pattern.equals(specifier)) {
                rest = "";
            }
            else {
                continue;
            }
            for (VirtualFile target : entry.getValue()) {
                VirtualFile file = rest.isEmpty() ? target : target.findFileByRelativePath(rest);
                if (file != null) {
                    result.add(file);
                }
            }
        }
    }

    /**
     * {@code paths} of a tsconfig: the pattern ({@code @/*}) → the directories of its targets ({@code ./src/*} relative
     * to {@code baseUrl}; a target without {@code *} is the file itself). Cached until the config changes; the
     * {@code extends}ed config is read through its own cache.
     */
    @RequiredReadAction
    private static Map<String, List<VirtualFile>> getPaths(PsiFile configFile) {
        return LanguageCachedValueUtil.getCachedValue(configFile, PATHS_KEY, () -> {
            List<Object> dependencies = new ArrayList<>();
            dependencies.add(configFile);
            return CachedValueProvider.Result.create(computePaths(configFile, dependencies, 0), dependencies.toArray());
        });
    }

    @RequiredReadAction
    private static Map<String, List<VirtualFile>> computePaths(PsiFile configFile, List<Object> dependencies, int depth) {
        Map<String, List<VirtualFile>> result = new LinkedHashMap<>();
        VirtualFile config = configFile.getVirtualFile();
        VirtualFile configDirectory = config != null ? config.getParent() : null;
        if (configDirectory == null || !(JsonLite.parse(configFile.getText()) instanceof Map<?, ?> json)) {
            return result;
        }
        if (json.get("compilerOptions") instanceof Map<?, ?> options && options.get("paths") instanceof Map<?, ?> paths) {
            VirtualFile base = options.get("baseUrl") instanceof String baseUrl ? configDirectory.findFileByRelativePath(baseUrl) : configDirectory;
            for (Map.Entry<?, ?> entry : paths.entrySet()) {
                List<VirtualFile> targets = new ArrayList<>();
                if (base != null && entry.getValue() instanceof List<?> list) {
                    for (Object target : list) {
                        String path = String.valueOf(target);
                        VirtualFile file = base.findFileByRelativePath(path.endsWith("*") ? path.substring(0, path.length() - 1) : path);
                        if (file != null) {
                            targets.add(file);
                        }
                    }
                }
                result.put(String.valueOf(entry.getKey()), targets);
            }
        }
        // an own "paths" replaces the inherited ones, as in TypeScript
        if (result.isEmpty() && json.get("extends") instanceof String parent && depth < 5) {
            VirtualFile parentConfig = configDirectory.findFileByRelativePath(parent.endsWith(".json") ? parent : parent + ".json");
            PsiFile parentFile = parentConfig != null ? configFile.getManager().findFile(parentConfig) : null;
            if (parentFile != null) {
                dependencies.add(parentFile);
                result.putAll(computePaths(parentFile, dependencies, depth + 1));
            }
        }
        return result;
    }
}
