package org.jetbrains.vuejs.html;

import consulo.application.ReadAction;
import consulo.it.AllowLogError;
import consulo.it.CodeInsightTestFixture;
import consulo.it.HeadlessProjectExtension;
import consulo.language.psi.PsiDirectory;
import consulo.language.psi.PsiFile;
import consulo.fileTemplate.FileTemplate;
import org.jetbrains.vuejs.VueCreateFromTemplateHandler;
import org.jetbrains.vuejs.VueDefaultTemplatePropertiesProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The variables of the single-file component templates.
 */
@ExtendWith(HeadlessProjectExtension.class)
@AllowLogError({
    "consulo.language.impl.internal.psi.resolve.reference.ReferenceProvidersRegistryImpl",
    "consulo.xml.impl.internal.ExternalResource",
    "consulo.component.internal.NewExtensionPointImpl"
})
public class VueFileTemplateTest {
    @Test
    public void testTypeScriptProjectProperties(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("package.json", "{ \"name\": \"app\" }");
        fixture.addFileToProject("tsconfig.json", "{}");
        fixture.addFileToProject("src/A.vue", "<template><a/></template>\n<style lang=\"scss\"></style>");
        fixture.addFileToProject("src/B.vue", "<template><b/></template>\n<style scoped lang=\"scss\"></style>");
        fixture.addFileToProject("src/C.vue", "<template><c/></template>\n<style lang=\"less\"></style>");
        PsiFile file = fixture.configureByText("App.vue", "<template><div/></template>");
        Map<String, Object> props = ReadAction.compute(() -> {
            PsiDirectory directory = Objects.requireNonNull(file.getContainingDirectory());
            Map<String, Object> result = new HashMap<>();
            new VueDefaultTemplatePropertiesProvider().fillProperties(directory, result);
            return result;
        });
        assertEquals("setup", props.get("SCRIPT_SETUP_ATTR"));
        assertEquals(" lang=\"ts\"", props.get("SCRIPT_LANG_ATTR"));
        assertEquals(true, props.get("USE_DEFINE_COMPONENT"));
        assertEquals(" lang=\"scss\"", props.get("STYLE_LANG_ATTR"));
    }

    @Test
    public void testClassApiTemplate(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("package.json", "{ \"name\": \"app\", \"dependencies\": { \"vue\": \"^3.0.0\", \"vue-class-component\": \"^8.0.0-rc.1\" } }");
        PsiFile file = fixture.configureByText("Old.vue", "<template><div/></template>");
        String text = ReadAction.compute(() -> {
            PsiDirectory directory = Objects.requireNonNull(file.getContainingDirectory());
            Map<String, Object> props = new HashMap<>();
            new VueDefaultTemplatePropertiesProvider().fillProperties(directory, props);
            assertEquals("vue-class-component", props.get("CLASS_COMPONENT_LIB"));
            assertEquals("Options", props.get("CLASS_COMPONENT_DECORATOR"));
            props.put(FileTemplate.ATTRIBUTE_NAME, "1st-card");
            new VueCreateFromTemplateHandler().prepareProperties(props);
            return String.valueOf(props.get("COMPONENT_NAME"));
        });
        // no FileTemplateManager headless: the class name and the template resource
        assertEquals("_st-card", text);
        try (var stream = VueCreateFromTemplateHandler.class.getResourceAsStream(
            "/fileTemplates/internal/" + VueCreateFromTemplateHandler.VUE_CLASS_API_TEMPLATE_NAME + ".vue.ft")) {
            String template = new String(Objects.requireNonNull(stream).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertEquals(true, template.contains("@${CLASS_COMPONENT_DECORATOR}({})"), template);
        }
    }
}
