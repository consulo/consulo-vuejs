package org.jetbrains.vuejs.codeInsight;

import java.util.Collections;
import consulo.virtualFileSystem.VirtualFileManager;
import consulo.language.psi.PsiModificationTracker;
import consulo.util.dataholder.Key;
import consulo.language.psi.util.LanguageCachedValueUtil;
import consulo.application.util.CachedValueProvider;
import consulo.application.util.CachedValue;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.JSProperty;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import consulo.javascript.ecmascript.psi.ES6FromClause;
import consulo.javascript.ecmascript.psi.ES6ImportDeclaration;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiManager;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.util.lang.StringUtil;
import consulo.virtualFileSystem.VirtualFile;
import consulo.annotation.access.RequiredReadAction;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiNamedElement;
import consulo.language.psi.resolve.PsiScopeProcessor;
import consulo.language.psi.resolve.ResolveState;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jetbrains.vuejs.model.VueContributor;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;

/**
 * The components a single-file component can use in its template: the declarations of {@code <script setup>}
 * (imports, {@code const Comp = defineAsyncComponent(...)}) and the {@code components} option.
 */
public final class VueComponents {
    private static final String COMPONENTS = "components";

    private VueComponents() {
    }

    /**
     * The component used by a tag ({@code <MyComp>}, {@code <my-comp>}), {@code null} for an HTML element.
     */
    @Nullable
    @RequiredReadAction
    public static PsiElement findComponent(VueFile vueFile, String tagName) {
        return getComponents(vueFile).entrySet().stream()
            .filter(entry -> matches(tagName, entry.getKey()))
            .map(Map.Entry::getValue)
            .findFirst()
            .orElse(null);
    }

    private static final Key<CachedValue<Map<String, PsiElement>>> COMPONENTS_KEY = Key.create("VueComponents.COMPONENTS");

    /**
     * The components by their names; cached until any PSI change (the global registrations live in other files) or a
     * VFS structure change (the web-types of new packages).
     */
    @RequiredReadAction
    public static Map<String, PsiElement> getComponents(VueFile vueFile) {
        return LanguageCachedValueUtil.getCachedValue(vueFile, COMPONENTS_KEY, () -> CachedValueProvider.Result.create(
            computeComponents(vueFile), PsiModificationTracker.MODIFICATION_COUNT, VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS));
    }

    @RequiredReadAction
    private static Map<String, PsiElement> computeComponents(VueFile vueFile) {
        Map<String, PsiElement> result = new LinkedHashMap<>();
        PsiScopeProcessor collector = (element, state) -> {
            if (element instanceof PsiNamedElement named && named.getName() != null && isComponentName(named.getName())) {
                result.putIfAbsent(named.getName(), element);
            }
            return true;
        };
        for (PsiElement content : VueScripts.getScriptContents(vueFile)) {
            VueScripts.processStatements(collector, content, vueFile);
            JSObjectLiteralExpression options = VueScripts.findOptions(content);
            if (options != null) {
                for (JSProperty option : options.getProperties()) {
                    if (COMPONENTS.equals(option.getName()) && option.getValue() instanceof JSObjectLiteralExpression components) {
                        for (JSProperty component : components.getProperties()) {
                            collector.execute(component, ResolveState.initial());
                        }
                    }
                }
            }
        }
        // global registrations, Nuxt, built-ins, libraries
        for (VueContributor contributor : VueContributor.EP_NAME.getExtensionList()) {
            contributor.contributeComponents(vueFile, result::putIfAbsent);
        }
        return Collections.unmodifiableMap(result);
    }

    /**
     * A component is used as {@code <MyComp>}, or {@code <my-comp>} in kebab-case; a lowercase name without a
     * hyphen is an HTML element ({@code <button>} is never the component {@code Button}).
     */
    public static boolean matches(String tagName, String componentName) {
        if (tagName.equals(componentName)) {
            return true;
        }
        return tagName.indexOf('-') > 0
            && (VueUtil.toAsset(tagName, true).equals(componentName) || VueUtil.toAsset(tagName).equals(componentName));
    }

    /**
     * The single-file component of a component declaration: {@code import MyComp from './MyComp.vue'} (also through
     * {@code components: { MyComp }}); relative specifiers and path aliases ({@link VuePathAliases}).
     */
    @Nullable
    @RequiredReadAction
    public static VueFile findComponentFile(PsiElement declaration) {
        if (declaration instanceof VueFile vueFile) {
            // Nuxt: the file is the component
            return vueFile;
        }
        PsiElement element = declaration;
        if (element instanceof JSReferenceExpression reference) {
            // app.component('MyComp', MyComp)
            PsiElement resolved = reference.resolve();
            if (resolved != null) {
                element = resolved;
            }
        }
        else if (element instanceof JSProperty property && property.getValue() instanceof JSReferenceExpression reference) {
            // components: { MyComp } / components: { Other: MyComp }
            PsiElement resolved = reference.resolve();
            if (resolved != null) {
                element = resolved;
            }
        }
        ES6ImportDeclaration importDeclaration = PsiTreeUtil.getParentOfType(element, ES6ImportDeclaration.class, false);
        ES6FromClause fromClause = importDeclaration != null ? importDeclaration.getFromClause() : null;
        String specifier = fromClause != null ? StringUtil.unquoteString(StringUtil.notNullize(fromClause.getReferenceText())) : null;
        if (specifier == null) {
            return null;
        }
        PsiFile file = element.getContainingFile();
        VirtualFile virtualFile = file != null ? file.getOriginalFile().getVirtualFile() : null;
        VirtualFile directory = virtualFile != null ? virtualFile.getParent() : null;
        if (directory == null) {
            return null;
        }
        PsiManager psiManager = PsiManager.getInstance(element.getProject());
        List<VirtualFile> candidates = new ArrayList<>();
        if (specifier.startsWith(".")) {
            for (String path : new String[]{specifier, specifier + ".vue"}) {
                VirtualFile target = directory.findFileByRelativePath(path);
                if (target != null) {
                    candidates.add(target);
                }
            }
        }
        else {
            // @/components/X.vue, ~/components/X
            for (VirtualFile target : VuePathAliases.resolve(psiManager, directory, specifier)) {
                candidates.add(target);
                VirtualFile parent = target.getParent();
                VirtualFile withExtension = parent != null && !target.getName().endsWith(".vue") ? parent.findChild(target.getName() + ".vue") : null;
                if (withExtension != null) {
                    candidates.add(withExtension);
                }
            }
            if (candidates.isEmpty() && specifier.indexOf('/') >= 0) {
                // @/components/X: the file is X.vue
                String withVue = specifier + ".vue";
                candidates.addAll(VuePathAliases.resolve(psiManager, directory, withVue));
            }
        }
        for (VirtualFile target : candidates) {
            if (!target.isDirectory() && psiManager.findFile(target) instanceof VueFile vueFile) {
                return vueFile;
            }
        }
        return null;
    }

    private static boolean isComponentName(String name) {
        return !name.isEmpty() && Character.isUpperCase(name.charAt(0)) || name.indexOf('-') > 0;
    }
}
