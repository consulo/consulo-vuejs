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
import consulo.annotation.access.RequiredReadAction;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiNamedElement;
import consulo.language.psi.resolve.PsiScopeProcessor;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jetbrains.vuejs.model.VueContributor;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The directives a single-file component can use, by their names without {@code v-} in kebab-case: the
 * {@code vFocusTrap} declarations of {@code <script setup>} ({@code v-focus-trap}), the {@code directives} option, and
 * the contributions ({@code app.directive(...)}, the built-ins).
 */
public final class VueDirectives {
    private static final String DIRECTIVES = "directives";

    private VueDirectives() {
    }

    private static final Key<CachedValue<Map<String, PsiElement>>> DIRECTIVES_KEY = Key.create("VueDirectives.DIRECTIVES");

    /**
     * Cached until any PSI change (the global registrations live in other files) or a VFS structure change.
     */
    @RequiredReadAction
    public static Map<String, PsiElement> getDirectives(VueFile vueFile) {
        return LanguageCachedValueUtil.getCachedValue(vueFile, DIRECTIVES_KEY, () -> CachedValueProvider.Result.create(
            computeDirectives(vueFile), PsiModificationTracker.MODIFICATION_COUNT, VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS));
    }

    @RequiredReadAction
    private static Map<String, PsiElement> computeDirectives(VueFile vueFile) {
        Map<String, PsiElement> result = new LinkedHashMap<>();
        PsiScopeProcessor collector = (element, state) -> {
            String name = element instanceof PsiNamedElement named ? named.getName() : null;
            if (name != null && name.length() > 1 && name.charAt(0) == 'v' && Character.isUpperCase(name.charAt(1))) {
                result.putIfAbsent(VueUtil.fromAsset(name.substring(1)), element);
            }
            return true;
        };
        for (PsiElement content : VueScripts.getScriptContents(vueFile)) {
            VueScripts.processStatements(collector, content, vueFile);
            JSObjectLiteralExpression options = VueScripts.findOptions(content);
            if (options == null) {
                continue;
            }
            for (JSProperty option : options.getProperties()) {
                if (DIRECTIVES.equals(option.getName()) && option.getValue() instanceof JSObjectLiteralExpression directives) {
                    for (JSProperty directive : directives.getProperties()) {
                        if (directive.getName() != null) {
                            result.putIfAbsent(VueUtil.fromAsset(directive.getName()), directive);
                        }
                    }
                }
            }
        }
        for (VueContributor contributor : VueContributor.EP_NAME.getExtensionList()) {
            contributor.contributeDirectives(vueFile, (name, declaration) -> result.putIfAbsent(VueUtil.fromAsset(name), declaration));
        }
        return Collections.unmodifiableMap(result);
    }

    @Nullable
    @RequiredReadAction
    public static PsiElement findDirective(VueFile vueFile, String name) {
        return getDirectives(vueFile).get(VueUtil.fromAsset(name));
    }
}
