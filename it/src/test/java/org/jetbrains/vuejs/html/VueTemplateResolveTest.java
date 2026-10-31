package org.jetbrains.vuejs.html;

import com.intellij.lang.javascript.psi.JSReferenceExpression;
import consulo.application.ReadAction;
import consulo.it.AllowLogError;
import consulo.it.CodeInsightTestFixture;
import consulo.it.HeadlessProjectExtension;
import consulo.language.inject.InjectedLanguageManager;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiNamedElement;
import consulo.language.psi.util.PsiTreeUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * The expressions of templates resolve into the component and the template scopes.
 */
@ExtendWith(HeadlessProjectExtension.class)
// the XML plugin can't load completely headless (see consulo-postcss' PostCssInlineResolveTest)
@AllowLogError({
    "consulo.language.impl.internal.psi.resolve.reference.ReferenceProvidersRegistryImpl",
    "consulo.xml.impl.internal.ExternalResource",
    "consulo.component.internal.NewExtensionPointImpl"
})
public class VueTemplateResolveTest {
    @Test
    public void testScriptSetupInInterpolation(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <div>{{ cou<caret>nt + 1 }}</div>
            </template>
            <script setup>
            const count = 1;
            </script>
            """, "count", "JSVariable");
    }

    @Test
    public void testScriptSetupFunctionInEvent(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <button @click="incr<caret>ement()">+</button>
            </template>
            <script setup>
            function increment() {}
            </script>
            """, "increment", "JSFunction");
    }

    @Test
    public void testScriptSetupImportInBind(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <div :title="for<caret>mat(1)"></div>
            </template>
            <script setup>
            import { format } from './util.js';
            </script>
            """, "format", null);
    }

    @Test
    public void testOptionsData(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <div v-if="vis<caret>ible">{{ message }}</div>
            </template>
            <script>
            export default {
              data() {
                return { visible: true, message: 'hi' };
              }
            };
            </script>
            """, "visible", "JSProperty");
    }

    @Test
    public void testOptionsMethodsAndProps(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <div @click="sel<caret>ect(id)"></div>
            </template>
            <script>
            export default {
              props: { id: Number },
              methods: {
                select(id) {}
              }
            };
            </script>
            """, "select", "JSProperty");
    }

    @Test
    public void testOptionsPropsArray(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <h1>{{ tit<caret>le }}</h1>
            </template>
            <script>
            export default {
              props: ['title', 'subtitle']
            };
            </script>
            """, "title", "JSNamedElement");
    }

    @Test
    public void testDefineProps(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <h1>{{ tit<caret>le }}</h1>
            </template>
            <script setup>
            const props = defineProps({ title: String });
            </script>
            """, "title", "JSProperty");
    }

    @Test
    public void testDefinePropsArrayWithDefaults(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <h1>{{ subt<caret>itle }}</h1>
            </template>
            <script setup>
            withDefaults(defineProps(['title', 'subtitle']), {});
            </script>
            """, "subtitle", "JSNamedElement");
    }

    @Test
    public void testOptionsInTypeScript(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <div @click="sel<caret>ect()">{{ count }}</div>
            </template>
            <script lang="ts">
            import { defineComponent } from 'vue';
            export default defineComponent({
              data() {
                return { count: 0 };
              },
              methods: {
                select(): void {}
              }
            });
            </script>
            """, "select", "JSProperty");
    }

    @Test
    public void testScriptSetupInTypeScript(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <div>{{ cou<caret>nt }}</div>
            </template>
            <script setup lang="ts">
            const count: number = 1;
            </script>
            """, "count", "JSVariable");
    }

    @Test
    public void testDefinePropsTypeLiteral(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <h1>{{ tit<caret>le }}</h1>
            </template>
            <script setup lang="ts">
            defineProps<{ title: string; count?: number }>();
            </script>
            """, "title", "JSNamedElement");
    }

    @Test
    public void testDefinePropsInterface(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <h1>{{ cou<caret>nt }}</h1>
            </template>
            <script setup lang="ts">
            interface Props {
              title: string;
              count?: number;
            }
            const props = withDefaults(defineProps<Props>(), { count: 0 });
            </script>
            """, "count", "JSNamedElement");
    }

    @Test
    public void testCompletionVariants(CodeInsightTestFixture fixture) throws Exception {
        String text = """
            <template>
              <div>{{ <caret>x }}</div>
            </template>
            <script setup>
            const count = 1;
            function increment() {}
            defineProps(['title']);
            </script>
            """;
        PsiFile file = fixture.configureByText("App.vue", text.replace(CARET, ""));
        ReadAction.run(() -> {
            java.util.Set<String> names = new java.util.HashSet<>();
            for (Object variant : findReference(file, text.indexOf(CARET)).getVariants()) {
                if (variant instanceof PsiNamedElement named) {
                    names.add(named.getName());
                }
                else if (variant instanceof consulo.language.editor.completion.lookup.LookupElement lookup) {
                    names.add(lookup.getLookupString());
                }
                else {
                    names.add(String.valueOf(variant));
                }
            }
            for (String expected : new String[]{"count", "increment", "title"}) {
                assertEquals(true, names.contains(expected), expected + " not in " + names);
            }
        });
    }

    @Test
    public void testVForVariable(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <ul>
                <li v-for="(item, index) in items">{{ it<caret>em.name }} {{ index }}</li>
              </ul>
            </template>
            <script setup>
            const items = [];
            </script>
            """, "item", "JSVariable");
    }

    @Test
    public void testVForCollection(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <ul>
                <li v-for="item in ite<caret>ms"></li>
              </ul>
            </template>
            <script setup>
            const items = [];
            </script>
            """, "items", "JSVariable");
    }

    @Test
    public void testSlotProps(CodeInsightTestFixture fixture) throws Exception {
        doTest(fixture, """
            <template>
              <MyList v-slot="{ row }">
                <span>{{ r<caret>ow }}</span>
              </MyList>
            </template>
            """, "row", "JSParameter");
    }

    @Test
    public void testUnresolved(CodeInsightTestFixture fixture) throws Exception {
        String text = """
            <template>
              <div>{{ unkn<caret>own }}</div>
            </template>
            <script setup>
            const count = 1;
            </script>
            """;
        PsiFile file = fixture.configureByText("App.vue", text.replace(CARET, ""));
        assertNull(ReadAction.compute(() -> findReference(file, text.indexOf(CARET)).resolve()));
    }

    private static final String CARET = "<caret>";

    private static void doTest(CodeInsightTestFixture fixture, String text, String name, @org.jspecify.annotations.Nullable String type)
        throws Exception {
        PsiFile file = fixture.configureByText("App.vue", text.replace(CARET, ""));
        ReadAction.run(() -> {
            JSReferenceExpression reference = findReference(file, text.indexOf(CARET));
            PsiElement resolved = reference.resolve();
            assertNotNull(resolved, "unresolved " + reference.getText());
            if (type != null) {
                assertEquals(name, ((PsiNamedElement) resolved).getName());
                assertEquals(true, implementsInterface(resolved.getClass(), type), resolved + " is not a " + type);
            }
        });
    }

    private static boolean implementsInterface(@org.jspecify.annotations.Nullable Class<?> c, String name) {
        if (c == null) {
            return false;
        }
        if (c.isInterface() && c.getSimpleName().equals(name)) {
            return true;
        }
        for (Class<?> i : c.getInterfaces()) {
            if (implementsInterface(i, name)) {
                return true;
            }
        }
        return implementsInterface(c.getSuperclass(), name);
    }

    private static JSReferenceExpression findReference(PsiFile file, int offset) {
        PsiElement injected = InjectedLanguageManager.getInstance(file.getProject()).findInjectedElementAt(file, offset);
        assertNotNull(injected, "no Vue expression at the caret");
        JSReferenceExpression reference = PsiTreeUtil.getParentOfType(injected, JSReferenceExpression.class);
        assertNotNull(reference, "no reference at the caret: " + injected);
        return reference;
    }
}
