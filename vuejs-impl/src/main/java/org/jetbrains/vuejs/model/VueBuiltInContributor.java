package org.jetbrains.vuejs.model;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.language.psi.PsiElement;
import org.jetbrains.vuejs.codeInsight.VueUtil;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jetbrains.vuejs.model.webTypes.VueWebTypesComponent;
import org.jetbrains.vuejs.model.webTypes.VueWebTypesEntry;
import org.jetbrains.vuejs.model.webTypes.VueWebTypesInfo;
import org.jetbrains.vuejs.model.webTypes.VueWebTypesSymbol;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * The built-ins of Vue from the web-types JetBrains bundles for Vue ({@code vue@3.6.0.web-types.json}): the components
 * {@code <Transition>}, {@code <TransitionGroup>}, {@code <KeepAlive>}, {@code <Teleport>}, {@code <Suspense>},
 * {@code <component>} (also in kebab-case) with their props / events / slots and documentation, and the directives
 * {@code v-if}, {@code v-for}, {@code v-model}, ...
 */
@ExtensionImpl
public class VueBuiltInContributor implements VueContributor {
    private static final String WEB_TYPES = "/web-types/vue@3.6.0.web-types.json";

    /**
     * Not in the web-types of Vue 3: {@code v-slot} / {@code #slot} (a template syntax there).
     */
    private static final List<String> EXTRA_DIRECTIVES = List.of("slot");

    private static final class Holder {
        static final List<VueWebTypesEntry> ENTRIES = load();

        private static List<VueWebTypesEntry> load() {
            try (InputStream stream = VueBuiltInContributor.class.getResourceAsStream(WEB_TYPES)) {
                return stream != null ? VueWebTypesEntry.parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8)) : List.of();
            }
            catch (IOException e) {
                return List.of();
            }
        }
    }

    public static List<VueWebTypesEntry> getEntries() {
        return Holder.ENTRIES;
    }

    @Override
    @RequiredReadAction
    public void contributeComponents(VueFile file, BiConsumer<String, PsiElement> consumer) {
        for (VueWebTypesEntry entry : getEntries()) {
            if (!entry.directive()) {
                String name = entry.symbol().name();
                consumer.accept(name, new VueWebTypesComponent(name, entry, file));
                String kebab = VueUtil.fromAsset(name);
                consumer.accept(kebab, new VueWebTypesComponent(kebab, entry, file));
            }
        }
    }

    @Override
    @RequiredReadAction
    public void contributeDirectives(VueFile file, BiConsumer<String, PsiElement> consumer) {
        for (VueWebTypesEntry entry : getEntries()) {
            if (entry.directive()) {
                consumer.accept(entry.symbol().name(), new VueWebTypesSymbol(entry.symbol(), file));
            }
        }
        for (String name : EXTRA_DIRECTIVES) {
            consumer.accept(name, new VueWebTypesSymbol(new VueWebTypesInfo(name, null, null, false), file));
        }
    }
}
