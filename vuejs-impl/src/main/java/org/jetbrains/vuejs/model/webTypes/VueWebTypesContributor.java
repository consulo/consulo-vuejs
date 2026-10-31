package org.jetbrains.vuejs.model.webTypes;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiManager;
import consulo.application.progress.ProgressManager;
import consulo.application.util.CachedValue;
import consulo.application.util.CachedValueProvider;
import consulo.application.util.CachedValuesManager;
import consulo.util.dataholder.Key;
import consulo.project.Project;
import consulo.virtualFileSystem.VirtualFile;
import consulo.virtualFileSystem.VirtualFileManager;
import org.jetbrains.vuejs.codeInsight.VueUtil;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jetbrains.vuejs.model.VueContributor;
import org.jetbrains.vuejs.util.JsonLite;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * The components and directives of the web-types of the libraries (the {@code "web-types"} of the {@code package.json}
 * of the dependencies; JetBrains reads them as PolySymbols): {@code contributions.html.vue-components} /
 * {@code vue-directives}, and the older {@code contributions.html.tags} / {@code attributes}.
 */
@ExtensionImpl
public class VueWebTypesContributor implements VueContributor {
    private static final Key<Map<String, CachedValue<List<Entry>>>> CACHE = Key.create("VueWebTypesContributor");

    /**
     * A component / directive of a web-types file (the file is resolved to PSI on use).
     */
    private record Entry(VueWebTypesEntry entry, VirtualFile file) {
    }

    @Override
    @RequiredReadAction
    public void contributeComponents(VueFile file, BiConsumer<String, PsiElement> consumer) {
        PsiManager psiManager = PsiManager.getInstance(file.getProject());
        for (Entry entry : getEntries(file)) {
            PsiFile webTypes = entry.entry().directive() ? null : psiManager.findFile(entry.file());
            if (webTypes != null) {
                String name = entry.entry().symbol().name();
                consumer.accept(name, new VueWebTypesComponent(name, entry.entry(), webTypes));
            }
        }
    }

    @Override
    @RequiredReadAction
    public void contributeDirectives(VueFile file, BiConsumer<String, PsiElement> consumer) {
        PsiManager psiManager = PsiManager.getInstance(file.getProject());
        for (Entry entry : getEntries(file)) {
            PsiFile webTypes = entry.entry().directive() ? psiManager.findFile(entry.file()) : null;
            if (webTypes != null) {
                consumer.accept(entry.entry().symbol().name(), new VueWebTypesSymbol(entry.entry().symbol(), webTypes));
            }
        }
    }

    private static List<Entry> getEntries(VueFile file) {
        VirtualFile virtualFile = file.getOriginalFile().getVirtualFile();
        for (VirtualFile directory = virtualFile != null ? virtualFile.getParent() : null; directory != null; directory = directory.getParent()) {
            VirtualFile nodeModules = directory.findChild("node_modules");
            if (nodeModules != null && nodeModules.isDirectory()) {
                // per node_modules directory: the URL is the key and the only input of the provider; held by the project
                Project project = file.getProject();
                Map<String, CachedValue<List<Entry>>> cache = project.putUserDataIfAbsent(CACHE, new ConcurrentHashMap<>());
                return cache.computeIfAbsent(nodeModules.getUrl(),
                    url -> CachedValuesManager.getManager(project).createCachedValue(() -> scan(nodeModules), false)).getValue();
            }
        }
        return List.of();
    }

    /**
     * The web-types of the dependencies of the {@code package.json} next to {@code nodeModules}; depends on the files
     * read and on the VFS structure (packages installed / removed).
     */
    private static CachedValueProvider.Result<List<Entry>> scan(VirtualFile nodeModules) {
        List<Entry> result = new ArrayList<>();
        List<Object> dependencies = new ArrayList<>();
        dependencies.add(VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS);
        VirtualFile root = nodeModules.getParent();
        VirtualFile packageJson = root != null ? root.findChild("package.json") : null;
        if (packageJson != null) {
            dependencies.add(packageJson);
        }
        if (packageJson == null || !(JsonLite.parse(loadText(packageJson)) instanceof Map<?, ?> project)) {
            return CachedValueProvider.Result.create(result, dependencies.toArray());
        }
        for (String dependencyKind : List.of("dependencies", "devDependencies")) {
            if (!(project.get(dependencyKind) instanceof Map<?, ?> map)) {
                continue;
            }
            for (Object dependency : map.keySet()) {
                ProgressManager.checkCanceled();
                VirtualFile packageDirectory = nodeModules.findFileByRelativePath(String.valueOf(dependency));
                if (packageDirectory == null) {
                    continue;
                }
                VirtualFile dependencyJson = packageDirectory.findChild("package.json");
                if (dependencyJson == null) {
                    continue;
                }
                dependencies.add(dependencyJson);
                if (!(JsonLite.parse(loadText(dependencyJson)) instanceof Map<?, ?> dependencyPackage)) {
                    continue;
                }
                Object webTypes = dependencyPackage.get("web-types");
                List<Object> paths = webTypes instanceof List<?> list ? new ArrayList<>(list) : webTypes != null ? List.of(webTypes) : List.of();
                for (Object path : paths) {
                    VirtualFile webTypesFile = packageDirectory.findFileByRelativePath(String.valueOf(path));
                    if (webTypesFile != null) {
                        dependencies.add(webTypesFile);
                        for (VueWebTypesEntry entry : VueWebTypesEntry.parse(loadText(webTypesFile))) {
                            result.add(new Entry(entry, webTypesFile));
                        }
                    }
                }
            }
        }
        return CachedValueProvider.Result.create(List.copyOf(result), dependencies.toArray());
    }

    private static String loadText(VirtualFile file) {
        try {
            return new String(file.contentsToByteArray(), StandardCharsets.UTF_8);
        }
        catch (IOException e) {
            return "";
        }
    }

    /**
     * For the tests: the components of a web-types text by name with their props.
     */
    static Map<String, List<String>> parseComponentProps(String text) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (VueWebTypesEntry entry : VueWebTypesEntry.parse(text)) {
            result.put(entry.directive() ? "v-" + VueUtil.fromAsset(entry.symbol().name()) : entry.symbol().name(),
                entry.props().stream().map(VueWebTypesInfo::name).toList());
        }
        return result;
    }
}
