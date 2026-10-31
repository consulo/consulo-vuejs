package org.jetbrains.vuejs.html;

import consulo.application.ReadAction;
import consulo.it.AllowLogError;
import consulo.it.CodeInsightTestFixture;
import consulo.it.HeadlessProjectExtension;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiNamedElement;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.xml.descriptor.XmlElementDescriptor;
import consulo.xml.language.psi.XmlTag;
import org.jetbrains.vuejs.codeInsight.tags.VueElementDescriptor;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Tags of templates using the components of the file, and the directives of HTML tags.
 */
@ExtendWith(HeadlessProjectExtension.class)
@AllowLogError({
    "consulo.language.impl.internal.psi.resolve.reference.ReferenceProvidersRegistryImpl",
    "consulo.xml.impl.internal.ExternalResource",
    "consulo.component.internal.NewExtensionPointImpl"
})
public class VueComponentTagTest {
    private static final String CARET = "<caret>";

    @Test
    public void testScriptSetupImport(CodeInsightTestFixture fixture) throws Exception {
        assertComponent(fixture, """
            <template>
              <div><My<caret>Button label="x" @click="go"></MyButton></div>
            </template>
            <script setup>
            import MyButton from './MyButton.vue';
            function go() {}
            </script>
            """, "MyButton");
    }

    @Test
    public void testKebabCase(CodeInsightTestFixture fixture) throws Exception {
        assertComponent(fixture, """
            <template>
              <my-<caret>button></my-button>
            </template>
            <script setup>
            import MyButton from './MyButton.vue';
            </script>
            """, "MyButton");
    }

    @Test
    public void testComponentsOption(CodeInsightTestFixture fixture) throws Exception {
        assertComponent(fixture, """
            <template>
              <Todo<caret>Item></TodoItem>
            </template>
            <script>
            import TodoItem from './TodoItem.vue';
            export default {
              components: { TodoItem }
            };
            </script>
            """, "TodoItem");
    }

    @Test
    public void testHtmlTagIsNotComponent(CodeInsightTestFixture fixture) throws Exception {
        XmlElementDescriptor descriptor = descriptorAtCaret(fixture, """
            <template>
              <but<caret>ton></button>
            </template>
            <script setup>
            import Button from './Button.vue';
            </script>
            """);
        assertFalse(descriptor instanceof VueElementDescriptor, String.valueOf(descriptor));
    }

    @Test
    public void testDirectiveAttributes(CodeInsightTestFixture fixture) throws Exception {
        String text = """
            <template>
              <d<caret>iv v-if="a" :title="b" @click="c" v-my-directive.mod="d" key="e" class="f"></div>
            </template>
            """;
        PsiFile file = fixture.configureByText("App.vue", text.replace(CARET, ""));
        ReadAction.run(() -> {
            XmlTag tag = PsiTreeUtil.getParentOfType(file.findElementAt(text.indexOf(CARET)), XmlTag.class);
            assertNotNull(tag);
            XmlElementDescriptor descriptor = tag.getDescriptor();
            assertNotNull(descriptor, "no descriptor of div");
            for (String attribute : new String[]{"v-if", ":title", "@click", "v-my-directive.mod", "key", "class"}) {
                assertNotNull(descriptor.getAttributeDescriptor(attribute, tag), "unknown attribute " + attribute);
            }
        });
    }

    @Test
    public void testComponentProps(CodeInsightTestFixture fixture) throws Exception {
        // configureByText creates its file in src/
        fixture.addFileToProject("src/MyButton.vue", """
            <template><button>{{ label }}</button></template>
            <script setup lang="ts">
            defineProps<{ label: string; maxCount?: number }>();
            </script>
            """);
        String text = """
            <template>
              <My<caret>Button label="x" :max-count="2" class="c"></MyButton>
            </template>
            <script setup>
            import MyButton from './MyButton.vue';
            </script>
            """;
        PsiFile file = fixture.configureByText("App.vue", text.replace(CARET, ""));
        ReadAction.run(() -> {
            XmlTag tag = PsiTreeUtil.getParentOfType(file.findElementAt(text.indexOf(CARET)), XmlTag.class);
            assertNotNull(tag);
            XmlElementDescriptor descriptor = tag.getDescriptor();
            assertInstanceOf(VueElementDescriptor.class, descriptor);
            assertPropDeclaration(descriptor, tag, "label", "label");
            assertPropDeclaration(descriptor, tag, ":max-count", "maxCount");
            assertNotNull(descriptor.getAttributeDescriptor("class", tag), "fallthrough attribute");
            java.util.Set<String> names = new java.util.HashSet<>();
            for (consulo.xml.descriptor.XmlAttributeDescriptor attribute : descriptor.getAttributesDescriptors(tag)) {
                names.add(attribute.getName());
            }
            assertEquals(java.util.Set.of("label", "max-count"), names);
        });
    }

    @Test
    public void testComponentEmits(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("src/MyInput.vue", """
            <template><input/></template>
            <script setup lang="ts">
            defineEmits<{ (e: 'change', value: string): void; (e: 'update:modelValue', value: string): void }>();
            </script>
            """);
        fixture.addFileToProject("src/MyList.vue", """
            <template><ul/></template>
            <script>
            export default { emits: ['select', 'itemRemoved'] };
            </script>
            """);
        String text = """
            <template>
              <My<caret>Input @change="a" @update:modelValue="b"></MyInput>
              <MyList @select="c" @item-removed="d"></MyList>
            </template>
            <script setup>
            import MyInput from './MyInput.vue';
            import MyList from './MyList.vue';
            </script>
            """;
        PsiFile file = fixture.configureByText("App.vue", text.replace(CARET, ""));
        ReadAction.run(() -> {
            XmlTag input = PsiTreeUtil.getParentOfType(file.findElementAt(text.indexOf(CARET)), XmlTag.class);
            assertNotNull(input);
            XmlTag list = null;
            for (XmlTag sibling : input.getParentTag().getSubTags()) {
                if ("MyList".equals(sibling.getName())) {
                    list = sibling;
                }
            }
            assertNotNull(list);
            assertPropDeclaration(input.getDescriptor(), input, "@change", "change");
            assertPropDeclaration(input.getDescriptor(), input, "@update:modelValue", "update:modelValue");
            assertPropDeclaration(list.getDescriptor(), list, "@select", "select");
            assertPropDeclaration(list.getDescriptor(), list, "@item-removed", "itemRemoved");
        });
    }

    @Test
    public void testTagNameCompletion(CodeInsightTestFixture fixture) throws Exception {
        String text = """
            <template>
              <di<caret>v></div>
            </template>
            <script setup>
            import MyButton from './MyButton.vue';
            import TodoItem from './TodoItem.vue';
            </script>
            """;
        PsiFile file = fixture.configureByText("App.vue", text.replace(CARET, ""));
        ReadAction.run(() -> {
            XmlTag tag = PsiTreeUtil.getParentOfType(file.findElementAt(text.indexOf(CARET)), XmlTag.class);
            assertNotNull(tag);
            java.util.List<consulo.language.editor.completion.lookup.LookupElement> elements = new java.util.ArrayList<>();
            new org.jetbrains.vuejs.codeInsight.tags.VueTagNameProvider().addTagNameVariants(elements, tag, "");
            java.util.Set<String> names = new java.util.HashSet<>();
            elements.forEach(element -> names.add(element.getLookupString()));
            // the imported components and the built-ins of Vue
            assertEquals(true, names.containsAll(java.util.Set.of("MyButton", "my-button", "TodoItem", "todo-item", "Transition", "keep-alive")), names.toString());
        });
    }

    @Test
    public void testGlobalRegistration(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("src/MyButton.vue", """
            <template><button/></template>
            <script setup>
            defineProps(['label']);
            </script>
            """);
        fixture.addFileToProject("src/main.js", """
            import { createApp } from 'vue';
            import App from './App.vue';
            import MyButton from './MyButton.vue';
            const app = createApp(App);
            app.component('MyButton', MyButton);
            app.mount('#app');
            """);
        String text = """
            <template>
              <My<caret>Button label="x"></MyButton>
            </template>
            """;
        PsiFile file = fixture.configureByText("App.vue", text.replace(CARET, ""));
        ReadAction.run(() -> {
            XmlTag tag = PsiTreeUtil.getParentOfType(file.findElementAt(text.indexOf(CARET)), XmlTag.class);
            assertNotNull(tag);
            XmlElementDescriptor descriptor = tag.getDescriptor();
            assertInstanceOf(VueElementDescriptor.class, descriptor);
            assertPropDeclaration(descriptor, tag, "label", "label");
        });
    }

    @Test
    public void testNuxtComponents(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("nuxt.config.ts", "export default defineNuxtConfig({});");
        fixture.addFileToProject("components/base/Button.vue", """
            <template><button/></template>
            <script setup lang="ts">
            defineProps<{ size: string }>();
            </script>
            """);
        String text = """
            <template>
              <Base<caret>Button size="1"></BaseButton>
              <base-button size="2"></base-button>
              <LazyBaseButton size="3"></LazyBaseButton>
            </template>
            """;
        PsiFile file = fixture.configureByText("App.vue", text.replace(CARET, ""));
        ReadAction.run(() -> {
            XmlTag first = PsiTreeUtil.getParentOfType(file.findElementAt(text.indexOf(CARET)), XmlTag.class);
            assertNotNull(first);
            for (XmlTag tag : first.getParentTag().getSubTags()) {
                XmlElementDescriptor descriptor = tag.getDescriptor();
                assertInstanceOf(VueElementDescriptor.class, descriptor, tag.getName());
                assertPropDeclaration(descriptor, tag, "size", "size");
            }
        });
    }

    @Test
    public void testVModel(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("src/MyInput.vue", """
            <template><input/></template>
            <script setup lang="ts">
            defineProps<{ modelValue: string; title: string }>();
            defineEmits<{ (e: 'update:modelValue', value: string): void }>();
            </script>
            """);
        String text = """
            <template>
              <My<caret>Input v-model="a" v-model:title="b"></MyInput>
            </template>
            <script setup>
            import MyInput from './MyInput.vue';
            </script>
            """;
        PsiFile file = fixture.configureByText("App.vue", text.replace(CARET, ""));
        ReadAction.run(() -> {
            XmlTag tag = PsiTreeUtil.getParentOfType(file.findElementAt(text.indexOf(CARET)), XmlTag.class);
            assertNotNull(tag);
            assertPropDeclaration(tag.getDescriptor(), tag, "v-model", "modelValue");
            assertPropDeclaration(tag.getDescriptor(), tag, "v-model:title", "title");
        });
    }

    private static void assertPropDeclaration(XmlElementDescriptor descriptor, XmlTag tag, String attribute, String prop) {
        consulo.xml.descriptor.XmlAttributeDescriptor attributeDescriptor = descriptor.getAttributeDescriptor(attribute, tag);
        assertNotNull(attributeDescriptor, attribute);
        PsiElement declaration = attributeDescriptor.getDeclaration();
        assertNotNull(declaration, "no prop declaration of " + attribute);
        assertEquals(prop, ((PsiNamedElement) declaration).getName());
    }

    private static void assertComponent(CodeInsightTestFixture fixture, String text, String name) throws Exception {
        XmlElementDescriptor descriptor = descriptorAtCaret(fixture, text);
        VueElementDescriptor vueDescriptor = assertInstanceOf(VueElementDescriptor.class, descriptor);
        ReadAction.run(() -> {
            PsiElement declaration = vueDescriptor.getDeclaration();
            assertEquals(name, ((PsiNamedElement) declaration).getName());
        });
    }

    @Nullable
    private static XmlElementDescriptor descriptorAtCaret(CodeInsightTestFixture fixture, String text) throws Exception {
        PsiFile file = fixture.configureByText("App.vue", text.replace(CARET, ""));
        return ReadAction.compute(() -> {
            XmlTag tag = PsiTreeUtil.getParentOfType(file.findElementAt(text.indexOf(CARET)), XmlTag.class);
            assertNotNull(tag);
            return tag.getDescriptor();
        });
    }
}
