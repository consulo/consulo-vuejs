package org.jetbrains.vuejs.html;

import consulo.application.ReadAction;
import consulo.document.Document;
import consulo.it.AllowLogError;
import consulo.it.CodeInsightTestFixture;
import consulo.it.HeadlessProjectExtension;
import consulo.language.psi.PsiDocumentManager;
import consulo.language.psi.PsiFile;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.project.Project;
import consulo.undoRedo.CommandProcessor;
import consulo.xml.language.psi.XmlTag;
import org.jetbrains.vuejs.codeInsight.tags.VueElementDescriptor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * The cached props / components follow the edits of other files.
 */
@ExtendWith(HeadlessProjectExtension.class)
@AllowLogError({
    "consulo.language.impl.internal.psi.resolve.reference.ReferenceProvidersRegistryImpl",
    "consulo.xml.impl.internal.ExternalResource",
    "consulo.component.internal.NewExtensionPointImpl"
})
public class VueCacheInvalidationTest {
    @Test
    public void testPropsFollowComponentEdits(CodeInsightTestFixture fixture) throws Exception {
        PsiFile card = fixture.addFileToProject("src/EditedCard.vue", "<script setup>\ndefineProps(['title']);\n</script>\n");
        PsiFile page = fixture.configureByText("EditedPage.vue", """
            <template><EditedCard title="a"/></template>
            <script setup>
            import EditedCard from './EditedCard.vue';
            </script>
            """);
        assertEquals(Set.of("title"), props(page, "EditedCard"));
        replaceText(fixture.getProject(), card, "<script setup>\ndefineProps(['title', 'subtitle']);\n</script>\n");
        assertEquals(Set.of("title", "subtitle"), props(page, "EditedCard"));
    }

    @Test
    public void testGlobalComponentsFollowRegistrations(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("src/GlobalCard.vue", "<script setup>\ndefineProps(['size']);\n</script>\n");
        PsiFile main = fixture.addFileToProject("src/main.js", "import { createApp } from 'vue';\nconst app = createApp({});\n");
        PsiFile page = fixture.configureByText("GlobalPage.vue", "<template><global-card size=\"1\"/></template>\n");
        assertNull(ReadAction.compute(() -> findTag(page, "global-card").getDescriptor() instanceof VueElementDescriptor ? "component" : null));
        replaceText(fixture.getProject(), main,
            "import { createApp } from 'vue';\nimport GlobalCard from './GlobalCard.vue';\nconst app = createApp({});\napp.component('GlobalCard', GlobalCard);\n");
        assertEquals(Set.of("size"), waitFor(() -> props(page, "global-card")));
    }

    private static Set<String> props(PsiFile page, String tagName) {
        return ReadAction.compute(() -> {
            VueElementDescriptor descriptor = assertInstanceOf(VueElementDescriptor.class, findTag(page, tagName).getDescriptor());
            return Set.copyOf(descriptor.getProps().keySet());
        });
    }

    private static XmlTag findTag(PsiFile file, String name) {
        for (XmlTag tag : PsiTreeUtil.findChildrenOfType(file, XmlTag.class)) {
            if (tag.getName().equals(name)) {
                return tag;
            }
        }
        throw new AssertionError("no <" + name + ">");
    }

    private static void replaceText(Project project, PsiFile file, String text) {
        project.getUIAccess().giveAndWait(() -> CommandProcessor.getInstance().newCommand().project(project).inWriteAction().run(() -> {
            Document document = Objects.requireNonNull(PsiDocumentManager.getInstance(project).getDocument(file));
            document.setText(text);
            PsiDocumentManager.getInstance(project).commitAllDocuments();
        }));
    }

    /**
     * The index of the edited file is updated asynchronously.
     */
    private static Set<String> waitFor(java.util.function.Supplier<Set<String>> query) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 10_000;
        Throwable last = null;
        while (System.currentTimeMillis() < deadline) {
            try {
                return query.get();
            }
            catch (AssertionError | RuntimeException e) {
                last = e;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("timeout", last);
    }
}
