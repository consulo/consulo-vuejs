package org.jetbrains.vuejs;

import consulo.annotation.component.ExtensionImpl;
import consulo.fileTemplate.FileTemplateContributor;
import consulo.fileTemplate.FileTemplateRegistrator;

@ExtensionImpl
public class VueFileTemplateContributor implements FileTemplateContributor {
    @Override
    public void register(FileTemplateRegistrator registrator) {
        registrator.registerInternalTemplate(VueCreateFromTemplateHandler.VUE_COMPOSITION_API_TEMPLATE_NAME);
        registrator.registerInternalTemplate(VueCreateFromTemplateHandler.VUE_OPTIONS_API_TEMPLATE_NAME);
        registrator.registerInternalTemplate(VueCreateFromTemplateHandler.VUE_CLASS_API_TEMPLATE_NAME);
    }
}
