package org.jetbrains.vuejs.model;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ComponentScope;
import consulo.annotation.component.ExtensionAPI;
import consulo.component.extension.ExtensionPointName;
import consulo.language.psi.PsiElement;
import org.jetbrains.vuejs.lang.html.VueFile;

import java.util.function.BiConsumer;

/**
 * Contributes the components and directives usable in the templates of a single-file component besides its own
 * imports / options (Consulo's replacement of JetBrains' PolySymbols scopes of Vue): global registrations, Nuxt,
 * the built-ins of Vue, the web-types of libraries, ...
 * <p>
 * Names: components as registered ({@code MyButton}, {@code my-button}, matched with both cases), directives without
 * {@code v-} ({@code focus} of {@code v-focus}).
 */
@ExtensionAPI(ComponentScope.APPLICATION)
public interface VueContributor {
    ExtensionPointName<VueContributor> EP_NAME = ExtensionPointName.create(VueContributor.class);

    @RequiredReadAction
    default void contributeComponents(VueFile file, BiConsumer<String, PsiElement> consumer) {
    }

    @RequiredReadAction
    default void contributeDirectives(VueFile file, BiConsumer<String, PsiElement> consumer) {
    }
}
