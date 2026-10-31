package org.jetbrains.vuejs.html;

import consulo.application.ReadAction;
import consulo.it.AllowLogError;
import consulo.it.CodeInsightTestFixture;
import consulo.it.HeadlessProjectExtension;
import consulo.language.editor.impl.internal.inspection.scheme.InspectionProfileImpl;
import consulo.language.editor.inspection.InspectionTool;
import consulo.language.editor.inspection.scheme.InspectionProjectProfileManager;
import consulo.language.editor.rawHighlight.HighlightInfo;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiNamedElement;
import consulo.language.psi.PsiReference;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.project.Project;
import consulo.xml.language.psi.XmlAttribute;
import consulo.xml.language.psi.XmlTag;
import org.jetbrains.vuejs.codeInsight.VueSlots;
import org.jetbrains.vuejs.codeInsight.tags.VueElementDescriptor;
import org.jetbrains.vuejs.inspections.VueDeprecatedSymbolInspection;
import org.jetbrains.vuejs.inspections.VueUnrecognizedDirectiveInspection;
import org.jetbrains.vuejs.inspections.VueUnrecognizedSlotInspection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Built-in components, directive and slot references (in place of JetBrains' PolySymbols).
 */
@ExtendWith(HeadlessProjectExtension.class)
@AllowLogError({
    "consulo.language.impl.internal.psi.resolve.reference.ReferenceProvidersRegistryImpl",
    "consulo.xml.impl.internal.ExternalResource",
    "consulo.component.internal.NewExtensionPointImpl"
})
public class VueSymbolsTest {
    private static final String CARET = "<caret>";

    @Test
    public void testBuiltInComponents(CodeInsightTestFixture fixture) throws Exception {
        PsiFile file = fixture.configureByText("App.vue", """
            <template>
              <div>
                <transition name="fade"><p/></transition>
                <KeepAlive><component :is="current"/></KeepAlive>
                <teleport to="body"/>
              </div>
            </template>
            """);
        ReadAction.run(() -> {
            for (XmlTag tag : PsiTreeUtil.findChildrenOfType(file, XmlTag.class)) {
                if (List.of("transition", "KeepAlive", "component", "teleport").contains(tag.getName())) {
                    assertInstanceOf(VueElementDescriptor.class, tag.getDescriptor(), tag.getName());
                }
            }
        });
    }

    @Test
    public void testScriptSetupDirective(CodeInsightTestFixture fixture) throws Exception {
        assertAttributeReference(fixture, """
            <template><input v-fo<caret>cus-trap /></template>
            <script setup>
            const vFocusTrap = { mounted: (el) => el.focus() };
            </script>
            """, "vFocusTrap");
    }

    @Test
    public void testOptionsAndGlobalDirectives(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("src/main.js", "import { createApp } from 'vue';\nconst app = createApp({});\napp.directive('tooltip', { mounted() {} });\n");
        assertAttributeReference(fixture, """
            <template><input v-hi<caret>ghlight="'red'" /></template>
            <script>
            export default { directives: { highlight: { mounted() {} } } };
            </script>
            """, "highlight");
        assertAttributeReference(fixture, """
            <template><input v-tool<caret>tip:top.lazy="'hi'" /></template>
            """, null);
    }

    @Test
    public void testSlots(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("src/MyCard.vue", """
            <template>
              <div><slot name="header"/><slot/></div>
            </template>
            """);
        assertAttributeReference(fixture, """
            <template>
              <MyCard><template #hea<caret>der>Title</template></MyCard>
            </template>
            <script setup>
            import MyCard from './MyCard.vue';
            </script>
            """, "slot");
    }

    @Test
    public void testUnrecognizedInspections(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("src/MyCard.vue", "<template><div><slot name=\"header\"/></div></template>");
        Project project = fixture.getProject();
        List<Class<? extends InspectionTool>> inspections = List.of(VueUnrecognizedDirectiveInspection.class, VueUnrecognizedSlotInspection.class);
        fixture.enableInspections(inspections);
        InspectionProfileImpl profile = (InspectionProfileImpl) InspectionProjectProfileManager.getInstance(project).getCurrentProfile();
        for (Class<? extends InspectionTool> inspection : inspections) {
            profile.enableTool(fixture.getInspectionToolWrapper(inspection).getShortName(), project);
        }
        PsiFile file = fixture.configureByText("Page.vue", """
            <template>
              <div v-if="a" v-show="b" v-unknown v-known>
                <MyCard>
                  <template #header>a</template>
                  <template #footer>b</template>
                </MyCard>
              </div>
            </template>
            <script setup>
            import MyCard from './MyCard.vue';
            const vKnown = {};
            </script>
            """);
        List<String> problems = new ArrayList<>();
        for (HighlightInfo info : fixture.doHighlighting()) {
            if (String.valueOf(info.getDescription().get()).contains("unrecognized")) {
                problems.add(file.getText().substring(info.getStartOffset(), info.getEndOffset()));
            }
        }
        assertEquals(java.util.Set.of("unknown", "footer"), java.util.Set.copyOf(problems));
        assertEquals(2, problems.size());
    }

    @Test
    public void testLibraryWebTypes(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("package.json", "{\"name\": \"app\", \"dependencies\": {\"my-ui\": \"1.0.0\"}}");
        fixture.addFileToProject("node_modules/my-ui/package.json", "{\"name\": \"my-ui\", \"web-types\": \"./web-types.json\"}");
        fixture.addFileToProject("node_modules/my-ui/web-types.json", """
            {"framework": "vue", "name": "my-ui", "contributions": {"html": {
              "vue-components": [{"name": "MyButton", "props": [{"name": "color"}], "js": {"events": [{"name": "press"}]},
                                  "slots": [{"name": "icon"}]}],
              "vue-directives": [{"name": "ripple"}]
            }}}
            """);
        PsiFile file = fixture.configureByText("WebTypes.vue", """
            <template>
              <my-button color="red" @press="go" v-ripple><template #icon>i</template></my-button>
            </template>
            """);
        ReadAction.run(() -> {
            XmlTag tag = PsiTreeUtil.findChildOfType(file, XmlTag.class).findFirstSubTag("my-button");
            assertNotNull(tag);
            VueElementDescriptor descriptor = assertInstanceOf(VueElementDescriptor.class, tag.getDescriptor());
            assertEquals(List.of("color"), List.copyOf(descriptor.getProps().keySet()));
            assertEquals(List.of("press"), List.copyOf(descriptor.getEmits().keySet()));
            assertNotNull(VueSlots.findSlot(tag.findFirstSubTag("template"), "icon"));
        });
        assertAttributeReference(fixture, """
            <template><my-button v-rip<caret>ple /></template>
            """, "ripple");
    }

    @Test
    public void testDeprecatedSymbols(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("package.json", "{\"name\": \"app\", \"dependencies\": {\"old-ui\": \"1.0.0\"}}");
        fixture.addFileToProject("node_modules/old-ui/package.json", "{\"name\": \"old-ui\", \"web-types\": \"web-types.json\"}");
        fixture.addFileToProject("node_modules/old-ui/web-types.json", """
            {"framework": "vue", "name": "old-ui", "contributions": {"html": {"vue-components": [
              {"name": "OldButton", "deprecated": true, "props": [{"name": "color"}]},
              {"name": "NewButton", "props": [{"name": "flat", "deprecated": "use variant"}, {"name": "variant"}]}
            ]}}}
            """);
        Project project = fixture.getProject();
        fixture.enableInspections(List.of(VueDeprecatedSymbolInspection.class));
        InspectionProfileImpl profile = (InspectionProfileImpl) InspectionProjectProfileManager.getInstance(project).getCurrentProfile();
        profile.enableTool(fixture.getInspectionToolWrapper(VueDeprecatedSymbolInspection.class).getShortName(), project);
        PsiFile file = fixture.configureByText("Old.vue", """
            <template>
              <div>
                <old-button color="red"/>
                <new-button flat variant="text"/>
                <my-list><template slot-scope="row">{{ row }}</template></my-list>
              </div>
            </template>
            """);
        List<String> problems = new ArrayList<>();
        for (HighlightInfo info : fixture.doHighlighting()) {
            if (String.valueOf(info.getDescription().get()).contains("deprecated.symbol")) {
                problems.add(file.getText().substring(info.getStartOffset(), info.getEndOffset()));
            }
        }
        assertEquals(java.util.Set.of("old-button", "flat", "slot-scope"), java.util.Set.copyOf(problems));
    }

    @Test
    public void testBuiltInWebTypes(CodeInsightTestFixture fixture) throws Exception {
        PsiFile file = fixture.configureByText("BuiltIns.vue", """
            <template>
              <transition name="fade" mode="out-in" @after-enter="done"><p v-if="ok"/></transition>
            </template>
            """);
        ReadAction.run(() -> {
            XmlTag transition = PsiTreeUtil.findChildOfType(file, XmlTag.class).findFirstSubTag("transition");
            assertNotNull(transition);
            VueElementDescriptor descriptor = assertInstanceOf(VueElementDescriptor.class, transition.getDescriptor());
            assertEquals(true, descriptor.getProps().keySet().containsAll(List.of("name", "mode", "appear")), descriptor.getProps().toString());
            assertEquals(true, descriptor.getEmits().containsKey("after-enter"));
            // the documentation of v-if
            XmlAttribute vIf = transition.findFirstSubTag("p").getAttribute("v-if");
            PsiElement directive = null;
            for (PsiReference reference : vIf.getReferences()) {
                if (reference instanceof org.jetbrains.vuejs.codeInsight.refs.VueReferenceContributor.DirectiveReference) {
                    directive = reference.resolve();
                }
            }
            assertNotNull(directive);
            String doc = new org.jetbrains.vuejs.model.webTypes.VueWebTypesDocumentationProvider().generateDoc(directive, vIf);
            assertNotNull(doc);
            assertEquals(true, doc.contains("https://v3.vuejs.org/api/directives.html#v-if"), doc);
        });
    }

    /**
     * @param name the name of the declaration, {@code null} for a declaration that isn't a named element (the second
     *             argument of {@code app.directive(...)})
     */
    private static void assertAttributeReference(CodeInsightTestFixture fixture, String text, String name) throws Exception {
        PsiFile file = fixture.configureByText("C" + Math.abs(text.hashCode()) + ".vue", text.replace(CARET, ""));
        ReadAction.run(() -> {
            XmlAttribute attribute = PsiTreeUtil.getParentOfType(file.findElementAt(text.indexOf(CARET)), XmlAttribute.class);
            assertNotNull(attribute);
            PsiElement resolved = null;
            for (PsiReference reference : attribute.getReferences()) {
                if (reference.getRangeInElement().shiftRight(attribute.getTextRange().getStartOffset()).containsOffset(text.indexOf(CARET))) {
                    resolved = reference.resolve();
                }
            }
            assertNotNull(resolved, "unresolved " + attribute.getName());
            if (name != null) {
                assertEquals(name, resolved instanceof PsiNamedElement named ? named.getName() : ((XmlTag) resolved).getName());
            }
        });
    }
}
