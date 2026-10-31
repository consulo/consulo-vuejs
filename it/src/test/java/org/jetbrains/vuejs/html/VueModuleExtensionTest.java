package org.jetbrains.vuejs.html;

import com.intellij.lang.javascript.psi.JSReferenceExpression;
import consulo.application.ReadAction;
import consulo.application.WriteAction;
import consulo.it.AllowLogError;
import consulo.it.CodeInsightTestFixture;
import consulo.it.HeadlessProjectExtension;
import consulo.it.HeadlessProjects;
import consulo.javascript.client.module.extension.ClientJavaScriptModuleExtension;
import consulo.javascript.client.module.sdk.ClientJavaScriptSdks;
import consulo.language.inject.InjectedLanguageManager;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiManager;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.module.Module;
import consulo.module.content.ModuleRootManager;
import consulo.module.content.layer.ModifiableRootModel;
import consulo.nodejs.packages.detect.NpmModuleExtensionDetector;
import consulo.nodejs.packages.detect.NpmModuleExtensions;
import consulo.virtualFileSystem.VirtualFile;
import org.jetbrains.vuejs.module.extension.VueModuleExtension;
import org.jetbrains.vuejs.module.extension.VueNpmModuleExtensionDetector;
import consulo.javascript.module.declarations.JavaScriptDeclarations;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Vue.js module extension: detected through the package.json, enabled with Web (the standard library of the
 * templates), the Nuxt auto-imports as global declarations.
 */
@ExtendWith(HeadlessProjectExtension.class)
@AllowLogError({
    "consulo.language.impl.internal.psi.resolve.reference.ReferenceProvidersRegistryImpl",
    "consulo.xml.impl.internal.ExternalResource",
    "consulo.component.internal.NewExtensionPointImpl"
})
public class VueModuleExtensionTest {
    private static final String CARET = "<caret>";

    @Test
    public void testDetectAndEnable(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("package.json", "{\"name\": \"app\", \"dependencies\": {\"vue\": \"^3.5.0\"}}");
        Module module = fixture.getModule();
        List<String> missing = ReadAction.compute(() -> NpmModuleExtensions.findMissing(module).stream().map(NpmModuleExtensionDetector::getExtensionId).toList());
        assertEquals(List.of(VueModuleExtension.ID), missing);
        enableVue(module);
        ReadAction.run(() -> {
            assertNotNull(module.getExtension(VueModuleExtension.ID));
            // the parent: Web
            assertNotNull(module.getExtension("client-javascript"));
            assertTrue(NpmModuleExtensions.findMissing(module).isEmpty());
        });
    }

    @Test
    public void testStandardLibraryInTemplates(CodeInsightTestFixture fixture) throws Exception {
        String text = "<template><div>{{ Da<caret>te.now() }}</div></template>\n";
        PsiFile file = fixture.configureByText("Clock.vue", text.replace(CARET, ""));
        int offset = text.indexOf(CARET);
        // no JavaScript extension: no standard library
        assertNull(ReadAction.compute(() -> findReference(file, offset).resolve()));
        enableVue(fixture.getModule());
        // the standard library comes with the SDK of Web (created by the IDE, attached here)
        ClientJavaScriptSdks.enableWeb(fixture.getModule(), ClientJavaScriptModuleExtension.DEFAULT_LIBRARIES);
        HeadlessProjects.awaitIdle(fixture.getProject());
        // the root change recreates the PSI of the file
        VirtualFile virtualFile = file.getVirtualFile();
        assertNotNull(waitFor(() -> ReadAction.compute(() -> {
            PsiFile current = PsiManager.getInstance(fixture.getProject()).findFile(virtualFile);
            return current != null ? findReference(current, offset).resolve() : null;
        })), "Date unresolved with Vue.js + Web");
    }

    @Test
    public void testNuxtGlobals(CodeInsightTestFixture fixture) throws Exception {
        doTestNuxtGlobals(fixture, "declare const useCounter: () => number\n");
    }

    /**
     * The form Nuxt generates.
     */
    @Test
    public void testNuxtDeclareGlobal(CodeInsightTestFixture fixture) throws Exception {
        doTestNuxtGlobals(fixture, """
            export {}
            declare global {
              const useCounter: () => number
            }
            """);
    }

    /**
     * {@code useFetch} is also one of the APIs {@code NuxtAutoImports} knows: the generated declaration wins.
     */
    @Test
    public void testGeneratedDeclarationsWinOverFallback(CodeInsightTestFixture fixture) throws Exception {
        fixture.addFileToProject("nuxt.config.ts", "export default defineNuxtConfig({});");
        fixture.addFileToProject(".nuxt/types/imports.d.ts", "export {}\ndeclare global {\n  const useFetch: (url: string) => unknown\n}\n");
        enableVue(fixture.getModule());
        String text = "<template><div>{{ useFe<caret>tch('/api') }}</div></template>\n";
        PsiFile page = fixture.configureByText("Fetch.vue", text.replace(CARET, ""));
        int offset = text.indexOf(CARET);
        PsiElement resolved = waitFor(() -> ReadAction.compute(() -> {
            PsiFile current = PsiManager.getInstance(fixture.getProject()).findFile(page.getVirtualFile());
            PsiElement element = current != null ? findReference(current, offset).resolve() : null;
            // the fallback resolves at once to nuxt.config.ts: wait for the library
            return element != null && "imports.d.ts".equals(element.getContainingFile().getName()) ? element : null;
        }));
        assertNotNull(resolved, "useFetch doesn't resolve to the generated declaration");
    }

    private static void doTestNuxtGlobals(CodeInsightTestFixture fixture, String imports) throws Exception {
        fixture.addFileToProject("nuxt.config.ts", "export default defineNuxtConfig({});");
        fixture.addFileToProject(".nuxt/types/imports.d.ts", imports);
        Module module = fixture.getModule();
        assertTrue(ReadAction.compute(() -> JavaScriptDeclarations.getRoots(ModuleRootManager.getInstance(module))).isEmpty());
        enableVue(module);
        // the declarations entry of the module: the existing one of the generated files
        List<String> files = ReadAction.compute(() -> JavaScriptDeclarations.getRoots(ModuleRootManager.getInstance(module)).stream().map(VirtualFile::getPath).toList());
        assertEquals(1, files.size(), files.toString());
        assertTrue(files.get(0).endsWith(".nuxt/types/imports.d.ts"), files.toString());
        // the declare global of the generated file in a template
        String text = "<template><div>{{ useCou<caret>nter() }}</div></template>\n";
        PsiFile page = fixture.configureByText("Counter.vue", text.replace(CARET, ""));
        int offset = text.indexOf(CARET);
        PsiElement resolved = waitFor(() -> ReadAction.compute(() -> {
            PsiFile current = PsiManager.getInstance(fixture.getProject()).findFile(page.getVirtualFile());
            return current != null ? findReference(current, offset).resolve() : null;
        }));
        assertNotNull(resolved, "useCounter unresolved");
        assertEquals("imports.d.ts", ReadAction.compute(() -> resolved.getContainingFile().getName()));
    }

    /**
     * Like the import of the package: the extension, then the configuration of the detector (the Nuxt declarations).
     */
    private static void enableVue(Module module) {
        WriteAction.run(() -> {
            ModifiableRootModel model = ModuleRootManager.getInstance(module).getModifiableModel();
            NpmModuleExtensions.enableWithParents(model, VueModuleExtension.ID);
            for (VirtualFile root : model.getContentRoots()) {
                new VueNpmModuleExtensionDetector().configure(model, root);
            }
            model.commit();
        });
    }

    private static JSReferenceExpression findReference(PsiFile file, int offset) {
        PsiElement injected = InjectedLanguageManager.getInstance(file.getProject()).findInjectedElementAt(file, offset);
        assertNotNull(injected, "no Vue expression at the caret");
        JSReferenceExpression reference = PsiTreeUtil.getParentOfType(injected, JSReferenceExpression.class);
        assertNotNull(reference);
        return reference;
    }

    /**
     * The libraries are indexed asynchronously after the root change.
     */
    private static <T> T waitFor(Supplier<T> query) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < deadline) {
            try {
                T value = query.get();
                if (value != null) {
                    return value;
                }
            }
            catch (RuntimeException | AssertionError ignored) {
                // IndexNotReadyException while indexing, the injection not there yet
            }
            Thread.sleep(100);
        }
        return null;
    }
}
