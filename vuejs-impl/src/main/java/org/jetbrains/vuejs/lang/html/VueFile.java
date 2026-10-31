package org.jetbrains.vuejs.lang.html;

import consulo.language.file.FileViewProvider;
import consulo.virtualFileSystem.fileType.FileType;
import consulo.xml.psi.impl.source.html.HtmlFileImpl;
import org.jetbrains.vuejs.lang.html.parser.VueFileElementType;

/**
 * A Vue single-file component: an HTML file with the {@code <template>}, {@code <script>} and {@code <style>} blocks.
 */
public class VueFile extends HtmlFileImpl {
    public VueFile(FileViewProvider provider) {
        super(provider, VueFileElementType.INSTANCE);
    }

    @Override
    public FileType getFileType() {
        return VueFileType.INSTANCE;
    }

    @Override
    public String toString() {
        return "VueFile:" + getName();
    }
}
