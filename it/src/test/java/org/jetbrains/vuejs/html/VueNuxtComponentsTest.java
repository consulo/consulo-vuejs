package org.jetbrains.vuejs.html;

import consulo.application.ReadAction;
import consulo.it.AllowLogError;
import consulo.it.CodeInsightTestFixture;
import consulo.it.HeadlessProjectExtension;
import org.jetbrains.vuejs.codeInsight.VueGlobalComponents;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The components of Nuxt: the {@code components} option of {@code nuxt.config} and the generated
 * {@code .nuxt/components.d.ts}.
 */
@ExtendWith(HeadlessProjectExtension.class)
@AllowLogError({
    "consulo.language.impl.internal.psi.resolve.reference.ReferenceProvidersRegistryImpl",
    "consulo.xml.impl.internal.ExternalResource",
    "consulo.component.internal.NewExtensionPointImpl"
})
public class VueNuxtComponentsTest {
    @Test
    public void testComponentsOption(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("nuxt.config.ts", """
            export default defineNuxtConfig({
              components: [
                { path: '~/components/ui', prefix: 'Ui', pathPrefix: false },
                '~/components'
              ]
            });
            """);
        fixture.addFileToProject("components/ui/forms/Input.vue", "<template><input/></template>");
        fixture.addFileToProject("components/base/Button.vue", "<template><button/></template>");
        Set<String> names = componentNames(fixture);
        // ui/forms/Input.vue: the prefix, no directories; also found through ~/components with its path
        assertEquals(true, names.containsAll(Set.of("UiInput", "LazyUiInput", "BaseButton", "LazyBaseButton")), names.toString());
    }

    @Test
    public void testDirsAndDisabled(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("nuxt.config.ts", "export default defineNuxtConfig({ components: { dirs: ['~~/widgets'] } });");
        fixture.addFileToProject("widgets/Clock.vue", "<template><span/></template>");
        fixture.addFileToProject("components/Ignored.vue", "<template><span/></template>");
        assertEquals(new TreeSet<>(Set.of("Clock", "LazyClock")), componentNames(fixture));
    }

    @Test
    public void testGeneratedList(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("nuxt.config.ts", "export default defineNuxtConfig({});");
        fixture.addFileToProject("components/Card.vue", "<template><div/></template>");
        fixture.addFileToProject(".nuxt/components.d.ts", """
            interface _GlobalComponents {
              'MyCard': typeof import("../components/Card.vue")['default']
              'LazyMyCard': typeof import("../components/Card.vue")['default']
            }
            export const MyCard: typeof import("../components/Card.vue")['default']
            """);
        assertEquals(new TreeSet<>(Set.of("MyCard", "LazyMyCard")), componentNames(fixture));
    }

    private static Set<String> componentNames(CodeInsightTestFixture fixture) {
        return ReadAction.compute(() -> new TreeSet<>(VueGlobalComponents.getComponents(fixture.getProject()).keySet()));
    }
}
