package org.jetbrains.vuejs.model;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.language.psi.PsiElement;
import org.jetbrains.vuejs.codeInsight.VueGlobalComponents;
import org.jetbrains.vuejs.lang.html.VueFile;

import java.util.function.BiConsumer;

/**
 * The global registrations of the project ({@code app.component(...)}, {@code app.directive(...)}) and the components
 * of Nuxt.
 */
@ExtensionImpl
public class VueGlobalContributor implements VueContributor {
    @Override
    @RequiredReadAction
    public void contributeComponents(VueFile file, BiConsumer<String, PsiElement> consumer) {
        VueGlobalComponents.getGlobals(file.getProject()).components().forEach(consumer);
    }

    @Override
    @RequiredReadAction
    public void contributeDirectives(VueFile file, BiConsumer<String, PsiElement> consumer) {
        VueGlobalComponents.getGlobals(file.getProject()).directives().forEach(consumer);
    }
}
