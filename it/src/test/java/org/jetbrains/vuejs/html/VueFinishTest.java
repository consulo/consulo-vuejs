package org.jetbrains.vuejs.html;

import com.intellij.lang.javascript.psi.JSReferenceExpression;
import consulo.application.ReadAction;
import consulo.it.AllowLogError;
import consulo.it.CodeInsightTestFixture;
import consulo.it.HeadlessProjectExtension;
import consulo.language.editor.impl.internal.inspection.scheme.InspectionProfileImpl;
import consulo.language.editor.inspection.InspectionTool;
import consulo.language.editor.inspection.scheme.InspectionProjectProfileManager;
import consulo.language.editor.intention.IntentionAction;
import consulo.language.editor.rawHighlight.HighlightInfo;
import consulo.language.inject.InjectedLanguageManager;
import consulo.language.psi.PsiDocumentManager;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiNamedElement;
import consulo.language.psi.PsiReference;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.project.Project;
import consulo.undoRedo.CommandProcessor;
import consulo.xml.descriptor.XmlAttributeDescriptor;
import consulo.xml.descriptor.XmlElementDescriptor;
import consulo.xml.language.psi.XmlTag;
import org.jetbrains.vuejs.inspections.DataFunctionInspection;
import org.jetbrains.vuejs.inspections.DuplicateTagInspection;
import org.jetbrains.vuejs.inspections.VueMissingComponentImportInspection;
import org.jetbrains.vuejs.inspections.VueUnresolvedFilterInspection;
import org.jetbrains.vuejs.lang.expr.psi.impl.VueJSFilterReferenceExpressionImpl;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Instance properties, defineModel, filters, inspections and Nuxt auto-imports.
 */
@ExtendWith(HeadlessProjectExtension.class)
@AllowLogError({
    "consulo.language.impl.internal.psi.resolve.reference.ReferenceProvidersRegistryImpl",
    "consulo.xml.impl.internal.ExternalResource",
    "consulo.component.internal.NewExtensionPointImpl"
})
public class VueFinishTest {
    private static final String CARET = "<caret>";

    // every configureByText of a test gets its own file
    private static int ourFileIndex;

    private static String nextFileName() {
        return "Component" + (ourFileIndex++) + ".vue";
    }

    @Test
    public void testEventAndInstanceMethods(CodeInsightTestFixture fixture) throws Exception {
        assertResolves(fixture, "<template><button @click=\"$emit('x', $ev<caret>ent)\"></button></template>", "$event");
        assertResolves(fixture, "<template><button @click=\"$em<caret>it('x')\"></button></template>", "$emit");
        assertResolves(fixture, "<template><div>{{ $att<caret>rs }}</div></template>", "$attrs");
    }

    @Test
    public void testDefineModel(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("src/MyInput.vue", """
            <template><input/></template>
            <script setup>
            const model = defineModel();
            const title = defineModel('title');
            </script>
            """);
        String text = "<template>\n  <My<caret>Input v-model=\"a\" v-model:title=\"b\" @update:modelValue=\"c\"></MyInput>\n</template>\n"
            + "<script setup>\nimport MyInput from './MyInput.vue';\n</script>\n";
        PsiFile file = fixture.configureByText("App.vue", text.replace(CARET, ""));
        ReadAction.run(() -> {
            XmlTag tag = PsiTreeUtil.getParentOfType(file.findElementAt(text.indexOf(CARET)), XmlTag.class);
            assertNotNull(tag);
            XmlElementDescriptor descriptor = tag.getDescriptor();
            assertDeclaration(descriptor, tag, "v-model", "modelValue");
            assertDeclaration(descriptor, tag, "v-model:title", "title");
            assertDeclaration(descriptor, tag, "@update:modelValue", "update:modelValue");
        });
    }

    @Test
    public void testFilters(CodeInsightTestFixture fixture) throws Exception {
        String text = "<template><p>{{ message | capi<caret>talize }}</p></template>\n"
            + "<script>\nexport default {\n  data() { return { message: 'x' }; },\n  filters: { capitalize(value) { return value; } }\n};\n</script>\n";
        PsiFile file = fixture.configureByText("App.vue", text.replace(CARET, ""));
        ReadAction.run(() -> {
            PsiElement injected = InjectedLanguageManager.getInstance(file.getProject()).findInjectedElementAt(file, text.indexOf(CARET));
            VueJSFilterReferenceExpressionImpl filter = PsiTreeUtil.getParentOfType(injected, VueJSFilterReferenceExpressionImpl.class);
            assertNotNull(filter);
            PsiReference reference = filter.getReference();
            PsiElement resolved = reference != null ? reference.resolve() : null;
            assertNotNull(resolved);
            assertEquals("capitalize", ((PsiNamedElement) resolved).getName());
        });
    }

    @Test
    public void testUnresolvedFilterInspection(CodeInsightTestFixture fixture) throws Exception {
        List<String> problems = highlight(fixture, List.of(VueUnresolvedFilterInspection.class),
            "<template><p>{{ message | known }} {{ message | unknown }}</p></template>\n"
                + "<script>\nexport default { filters: { known(v) { return v; } } };\n</script>\n", "unresolved.filter");
        assertEquals(List.of("unknown"), problems);
    }

    @Test
    public void testDataFunctionInspection(CodeInsightTestFixture fixture) throws Exception {
        String text = "<template><p/></template>\n<script>\nexport default {\n  data: { count: 0 }\n};\n</script>\n";
        String after = applyFix(fixture, DataFunctionInspection.class, text, "data", "wrap.with.function");
        assertEquals(true, after.contains("data() {return { count: 0 }}"), after);
    }

    @Test
    public void testDuplicateTagInspection(CodeInsightTestFixture fixture) throws Exception {
        List<String> problems = highlight(fixture, List.of(DuplicateTagInspection.class),
            "<template><p/></template>\n<template><b/></template>\n<script setup></script>\n<script>export default {}</script>\n",
            "duplicate.tag");
        assertEquals(List.of("template", "template"), problems);
    }

    @Test
    public void testMissingComponentImport(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("src/components/MyButton.vue", "<template><button/></template>");
        String text = "<template>\n  <MyButton></MyButton>\n</template>\n<script setup>\nconst a = 1;\n</script>\n";
        String after = applyFix(fixture, VueMissingComponentImportInspection.class, text, "MyButton", "import.component");
        assertEquals(true, after.contains("<script setup>\nimport MyButton from './components/MyButton.vue';\nconst a = 1;"), after);
    }

    @Test
    public void testMissingComponentImportWithoutScript(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("src/components/MyButton.vue", "<template><button/></template>");
        String after = applyFix(fixture, VueMissingComponentImportInspection.class, "<template>\n  <my-button></my-button>\n</template>\n",
            "my-button", "import.component");
        assertEquals(true, after.startsWith("<script setup>\nimport MyButton from './components/MyButton.vue';\n</script>\n"), after);
    }

    @Test
    public void testNuxtAutoImports(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("nuxt.config.ts", "export default defineNuxtConfig({});");
        fixture.addFileToProject("composables/useCounter.ts", "export function useCounter() { return 1; }");
        assertResolves(fixture, "<template><p>{{ useCou<caret>nter() }}</p></template>", "useCounter");
    }

    @Test
    public void testNuxtAutoImportsInScript(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("nuxt.config.ts", "export default defineNuxtConfig({});");
        fixture.addFileToProject("composables/useCounter.ts", "export function useCounter() { return 1; }");
        assertScriptResolves(fixture, "<script setup>\nconst counter = useCou<caret>nter();\nconst r = ref(1);\n</script>\n", "useCounter");
        assertScriptResolves(fixture, "<script setup>\nconst r = re<caret>f(1);\n</script>\n", "ref");
    }

    @Test
    public void testNuxtAutoImportsInTypeScript(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("nuxt.config.ts", "export default defineNuxtConfig({});");
        fixture.addFileToProject("composables/useCounter.ts", "export function useCounter() { return 1; }");
        assertScriptResolves(fixture, "<script setup lang=\"ts\">\nconst counter = useCou<caret>nter();\n</script>\n", "useCounter");
    }

    private static void assertResolves(CodeInsightTestFixture fixture, String text, String name) throws Exception {
        PsiFile file = fixture.configureByText(nextFileName(), text.replace(CARET, ""));
        ReadAction.run(() -> {
            PsiElement injected = InjectedLanguageManager.getInstance(file.getProject()).findInjectedElementAt(file, text.indexOf(CARET));
            assertNotNull(injected, "no Vue expression at the caret");
            JSReferenceExpression reference = PsiTreeUtil.getParentOfType(injected, JSReferenceExpression.class);
            assertNotNull(reference);
            PsiElement resolved = reference.resolve();
            assertNotNull(resolved, "unresolved " + reference.getText());
            assertEquals(name, ((PsiNamedElement) resolved).getName());
        });
    }

    private static void assertScriptResolves(CodeInsightTestFixture fixture, String text, String name) throws Exception {
        PsiFile file = fixture.configureByText(nextFileName(), text.replace(CARET, ""));
        ReadAction.run(() -> {
            PsiElement element = file.findElementAt(text.indexOf(CARET));
            PsiReference reference = null;
            for (PsiElement current = element; current != null && reference == null; current = current.getParent()) {
                reference = current.getReference();
            }
            assertNotNull(reference, "no reference at the caret: " + element);
            PsiElement resolved = reference.resolve();
            assertNotNull(resolved, "unresolved " + reference.getCanonicalText());
            assertEquals(name, ((PsiNamedElement) resolved).getName());
        });
    }

    private static void assertDeclaration(@Nullable XmlElementDescriptor descriptor, XmlTag tag, String attribute, String name) {
        assertNotNull(descriptor);
        XmlAttributeDescriptor attributeDescriptor = descriptor.getAttributeDescriptor(attribute, tag);
        assertNotNull(attributeDescriptor, attribute);
        PsiElement declaration = attributeDescriptor.getDeclaration();
        assertNotNull(declaration, "no declaration of " + attribute);
        assertEquals(name, ((PsiNamedElement) declaration).getName(), attribute);
    }

    private static void enable(CodeInsightTestFixture fixture, List<Class<? extends InspectionTool>> inspections) {
        Project project = fixture.getProject();
        fixture.enableInspections(inspections);
        InspectionProfileImpl profile = (InspectionProfileImpl) InspectionProjectProfileManager.getInstance(project).getCurrentProfile();
        for (Class<? extends InspectionTool> inspection : inspections) {
            profile.enableTool(fixture.getInspectionToolWrapper(inspection).getShortName(), project);
        }
    }

    private static List<String> highlight(CodeInsightTestFixture fixture, List<Class<? extends InspectionTool>> inspections, String text,
                                          String messageKey) throws Exception {
        enable(fixture, inspections);
        PsiFile file = fixture.configureByText("App.vue", text);
        List<String> problems = new ArrayList<>();
        for (HighlightInfo info : fixture.doHighlighting()) {
            if (String.valueOf(info.getDescription().get()).contains(messageKey)) {
                problems.add(file.getText().substring(info.getStartOffset(), info.getEndOffset()));
            }
        }
        return problems;
    }

    @Test
    public void testDuplicateTagFix(CodeInsightTestFixture fixture) throws Exception {
        enable(fixture, List.of(DuplicateTagInspection.class));
        Project project = fixture.getProject();
        PsiFile file = fixture.configureByText("Duplicate.vue", "<template><a/></template>\n<template><b/></template>\n<script></script>\n");
        IntentionAction fix = null;
        for (HighlightInfo info : fixture.doHighlighting()) {
            // the second <template>
            if (info.getStartOffset() > 10 && String.valueOf(info.getDescription().get()).contains("duplicate.tag")) {
                List<IntentionAction> fixes = new ArrayList<>();
                info.forEachQuickFix((action, range) -> fixes.add(action));
                fix = fixes.stream().filter(action -> action.getText().get().contains("remove.tag")).findFirst().orElse(null);
            }
        }
        assertNotNull(fix);
        IntentionAction action = fix;
        project.getUIAccess().giveAndWait(() -> CommandProcessor.getInstance().newCommand().project(project).inWriteAction().run(() -> {
            action.invoke(project, null, file);
            PsiDocumentManager.getInstance(project).commitAllDocuments();
        }));
        assertEquals("<template><a/></template>\n<script></script>\n", ReadAction.compute(file::getText));
    }

    @Test
    public void testXmlIdInspectionsSuppressed(CodeInsightTestFixture fixture) throws Exception {
        // the XML inspections don't run headless (the XML plugin loads partly): the suppression is checked directly
        String markup = "<div><p v-if=\"a\" id=\"same\"></p><p v-else id=\"same\"></p></div>";
        PsiFile html = fixture.configureByText("Ids.html", "<html><body>" + markup + "</body></html>");
        PsiFile vue = fixture.configureByText("Ids.vue", "<template>" + markup + "</template>");
        ReadAction.run(() -> {
            PsiElement inVue = vue.findElementAt(vue.getText().indexOf("same"));
            PsiElement inHtml = html.findElementAt(html.getText().indexOf("same"));
            assertNotNull(inVue);
            assertNotNull(inHtml);
            assertEquals(true, consulo.xml.editor.XmlSuppressionProvider.isSuppressed(inVue, "XmlDuplicatedId"));
            assertEquals(true, consulo.xml.editor.XmlSuppressionProvider.isSuppressed(inVue, "XmlInvalidId"));
            assertEquals(false, consulo.xml.editor.XmlSuppressionProvider.isSuppressed(inHtml, "XmlDuplicatedId"));
            assertEquals(false, consulo.xml.editor.XmlSuppressionProvider.isSuppressed(inVue, "HtmlUnknownTag"));
        });
    }

    private static String applyFix(CodeInsightTestFixture fixture, Class<? extends InspectionTool> inspection, String text, String problemText,
                                   String fixKey) throws Exception {
        enable(fixture, List.of(inspection));
        Project project = fixture.getProject();
        PsiFile file = fixture.configureByText("App.vue", text);
        List<IntentionAction> actions = new ArrayList<>();
        for (HighlightInfo info : fixture.doHighlighting()) {
            if (file.getText().substring(info.getStartOffset(), info.getEndOffset()).equals(problemText)) {
                info.forEachQuickFix((action, range) -> {
                    if (action.getText().get().contains(fixKey) && !actions.contains(action)) {
                        actions.add(action);
                    }
                });
            }
        }
        assertEquals(1, actions.size(), "fixes of " + problemText + ": " + actions);
        IntentionAction action = actions.get(0);
        project.getUIAccess().giveAndWait(() -> CommandProcessor.getInstance().newCommand().project(project).inWriteAction().run(() -> {
            action.invoke(project, null, file);
            PsiDocumentManager.getInstance(project).commitAllDocuments();
        }));
        return ReadAction.compute(file::getText);
    }
}
