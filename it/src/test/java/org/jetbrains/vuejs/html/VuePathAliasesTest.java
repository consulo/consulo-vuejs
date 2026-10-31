package org.jetbrains.vuejs.html;

import consulo.application.ReadAction;
import consulo.it.AllowLogError;
import consulo.it.CodeInsightTestFixture;
import consulo.it.HeadlessProjectExtension;
import consulo.language.psi.PsiFile;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.xml.language.psi.XmlTag;
import org.jetbrains.vuejs.codeInsight.tags.VueElementDescriptor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * The props of components imported with path aliases ({@code @/}, {@code ~/}, tsconfig {@code paths}).
 */
@ExtendWith(HeadlessProjectExtension.class)
@AllowLogError({
    "consulo.language.impl.internal.psi.resolve.reference.ReferenceProvidersRegistryImpl",
    "consulo.xml.impl.internal.ExternalResource",
    "consulo.component.internal.NewExtensionPointImpl"
})
public class VuePathAliasesTest {
    @Test
    public void testAtIsSrc(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("srcapp/package.json", "{\"name\": \"app\"}");
        fixture.addFileToProject("srcapp/src/components/AtCard.vue", "<script setup>\ndefineProps(['title']);\n</script>\n");
        PsiFile page = fixture.addFileToProject("srcapp/src/views/AtPage.vue", """
            <template><AtCard/></template>
            <script setup>
            import AtCard from '@/components/AtCard.vue';
            </script>
            """);
        assertEquals(Set.of("title"), props(page, "AtCard"));
    }

    @Test
    public void testTsconfigPaths(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("tsapp/package.json", "{\"name\": \"app\"}");
        fixture.addFileToProject("tsapp/tsconfig.json", "{\"extends\": \"./tsconfig.base.json\"}");
        fixture.addFileToProject("tsapp/tsconfig.base.json",
            "{\"compilerOptions\": {\"baseUrl\": \".\", \"paths\": {\"#ui/*\": [\"./lib/ui/*\"]}}}");
        fixture.addFileToProject("tsapp/lib/ui/UiButton.vue", "<script setup lang=\"ts\">\ndefineProps<{ size: string }>();\n</script>\n");
        PsiFile page = fixture.addFileToProject("tsapp/src/TsPage.vue", """
            <template><UiButton/></template>
            <script setup lang="ts">
            import UiButton from '#ui/UiButton';
            </script>
            """);
        assertEquals(Set.of("size"), props(page, "UiButton"));
    }

    @Test
    public void testNuxtAliases(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("nuxtapp/nuxt.config.ts", "export default defineNuxtConfig({});");
        fixture.addFileToProject("nuxtapp/package.json", "{\"name\": \"app\"}");
        fixture.addFileToProject("nuxtapp/app/components/NuxtCard.vue", "<script setup>\ndefineProps(['color']);\n</script>\n");
        fixture.addFileToProject("nuxtapp/shared/RootCard.vue", "<script setup>\ndefineProps(['root']);\n</script>\n");
        PsiFile page = fixture.addFileToProject("nuxtapp/app/pages/index.vue", """
            <template><NuxtCard/><RootCard/></template>
            <script setup>
            import NuxtCard from '~/components/NuxtCard.vue';
            import RootCard from '~~/shared/RootCard';
            </script>
            """);
        assertEquals(Set.of("color"), props(page, "NuxtCard"));
        assertEquals(Set.of("root"), props(page, "RootCard"));
    }

    private static Set<String> props(PsiFile page, String tagName) {
        return ReadAction.compute(() -> {
            for (XmlTag tag : PsiTreeUtil.findChildrenOfType(page, XmlTag.class)) {
                if (tag.getName().equals(tagName)) {
                    VueElementDescriptor descriptor = assertInstanceOf(VueElementDescriptor.class, tag.getDescriptor());
                    return Set.copyOf(descriptor.getProps().keySet());
                }
            }
            throw new AssertionError("no <" + tagName + ">");
        });
    }
}
