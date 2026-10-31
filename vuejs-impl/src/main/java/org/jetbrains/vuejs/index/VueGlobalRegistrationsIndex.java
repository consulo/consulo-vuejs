package org.jetbrains.vuejs.index;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.index.io.data.DataExternalizer;
import consulo.index.io.DataIndexer;
import consulo.index.io.EnumeratorIntegerDescriptor;
import consulo.index.io.EnumeratorStringDescriptor;
import consulo.index.io.ID;
import consulo.index.io.KeyDescriptor;
import consulo.javascript.language.JavaScriptFileType;
import consulo.language.psi.scope.GlobalSearchScope;
import consulo.language.psi.stub.DefaultFileTypeSpecificInputFilter;
import consulo.language.psi.stub.FileBasedIndex;
import consulo.language.psi.stub.FileBasedIndexExtension;
import consulo.language.psi.stub.FileContent;
import consulo.project.Project;
import consulo.typescript.TypeScriptFileType;
import consulo.virtualFileSystem.VirtualFile;
import org.jetbrains.vuejs.lang.html.VueFileType;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The global registrations of components and directives ({@code app.component('MyButton', MyButton)},
 * {@code Vue.directive('focus', {...})}; JetBrains keeps them in the stub index {@code VueGlobalDirectivesIndex} /
 * {@code VueComponentsIndex}). The key is {@code component:MyButton} / {@code directive:focus}, the value the offset
 * of the registration's second argument. The files are scanned as text: no PSI is built for the indexing, and resolve
 * loads only the files that register the asked name.
 */
@ExtensionImpl
public class VueGlobalRegistrationsIndex extends FileBasedIndexExtension<String, Integer> {
    public static final ID<String, Integer> INDEX_ID = ID.create("vue.global.registrations");

    public static final String COMPONENT = "component";
    public static final String DIRECTIVE = "directive";

    private static final Pattern REGISTRATION = Pattern.compile("\\.(component|directive)\\s*\\(\\s*(['\"`])([^'\"`\\n]+)\\2\\s*,\\s*");

    @Override
    public ID<String, Integer> getName() {
        return INDEX_ID;
    }

    @Override
    public DataIndexer<String, Integer, FileContent> getIndexer() {
        return inputData -> {
            Map<String, Integer> result = new HashMap<>();
            Matcher matcher = REGISTRATION.matcher(inputData.getContentAsText());
            while (matcher.find()) {
                result.putIfAbsent(matcher.group(1) + ":" + matcher.group(3), matcher.end());
            }
            return result;
        };
    }

    @Override
    public KeyDescriptor<String> getKeyDescriptor() {
        return EnumeratorStringDescriptor.INSTANCE;
    }

    @Override
    public DataExternalizer<Integer> getValueExternalizer() {
        return EnumeratorIntegerDescriptor.INSTANCE;
    }

    @Override
    public FileBasedIndex.InputFilter getInputFilter() {
        return new DefaultFileTypeSpecificInputFilter(JavaScriptFileType.INSTANCE, TypeScriptFileType.INSTANCE, VueFileType.INSTANCE);
    }

    @Override
    public boolean dependsOnFileContent() {
        return true;
    }

    @Override
    public int getVersion() {
        return 1;
    }

    /**
     * Passes the registrations of {@code kind} ({@link #COMPONENT} / {@link #DIRECTIVE}) in {@code scope} as
     * (name, file + offset of the second argument). Must not be called in dumb mode.
     */
    @RequiredReadAction
    public static void processRegistrations(Project project, String kind, GlobalSearchScope scope, RegistrationConsumer consumer) {
        FileBasedIndex index = FileBasedIndex.getInstance();
        String prefix = kind + ":";
        for (String key : index.getAllKeys(INDEX_ID, project)) {
            if (key.startsWith(prefix)) {
                String name = key.substring(prefix.length());
                index.processValues(INDEX_ID, key, null, (file, offset) -> {
                    consumer.accept(name, file, offset);
                    return true;
                }, scope);
            }
        }
    }

    @FunctionalInterface
    public interface RegistrationConsumer {
        void accept(String name, VirtualFile file, int offset);
    }
}
