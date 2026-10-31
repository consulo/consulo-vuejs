package org.jetbrains.vuejs.lang.html.parser;

import consulo.language.ast.IFileElementType;
import org.jetbrains.vuejs.lang.html.VueLanguage;

public final class VueFileElementType extends IFileElementType {
    public static final VueFileElementType INSTANCE = new VueFileElementType();

    private VueFileElementType() {
        super("VUE_FILE", VueLanguage.INSTANCE);
    }
}
