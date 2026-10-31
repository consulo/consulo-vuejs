package org.jetbrains.vuejs.lang.html;

import consulo.language.file.LanguageFileType;
import consulo.localize.LocalizeValue;
import consulo.ui.image.Image;
import consulo.vuejs.icon.VueIconGroup;
import consulo.vuejs.localize.VueLocalize;

public final class VueFileType extends LanguageFileType {
    public static final VueFileType INSTANCE = new VueFileType();
    public static final String DEFAULT_EXTENSION = "vue";

    private VueFileType() {
        super(VueLanguage.INSTANCE);
    }

    @Override
    public String getId() {
        return "Vue.js";
    }

    @Override
    public LocalizeValue getDescription() {
        return VueLocalize.filetypeVueDescription();
    }

    @Override
    public String getDefaultExtension() {
        return DEFAULT_EXTENSION;
    }

    @Override
    public Image getIcon() {
        return VueIconGroup.vue();
    }
}
