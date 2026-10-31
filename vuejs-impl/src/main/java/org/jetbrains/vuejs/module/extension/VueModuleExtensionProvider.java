package org.jetbrains.vuejs.module.extension;

import consulo.annotation.component.ExtensionImpl;
import consulo.localize.LocalizeValue;
import consulo.module.content.layer.ModuleExtensionProvider;
import consulo.module.content.layer.ModuleRootLayer;
import consulo.module.extension.ModuleExtension;
import consulo.module.extension.MutableModuleExtension;
import consulo.nodejs.newProjectOrModule.NodeJSNewModuleContext;
import consulo.ui.image.Image;
import consulo.vuejs.icon.VueIconGroup;
import consulo.vuejs.localize.VueLocalize;

@ExtensionImpl
public class VueModuleExtensionProvider implements ModuleExtensionProvider<VueModuleExtension> {
    @Override
    public String getId() {
        return VueModuleExtension.ID;
    }

    /**
     * Web: the browser libraries ({@code document}, {@code window}) of the templates and scripts.
     */
    @Override
    public String getParentId() {
        return NodeJSNewModuleContext.WEB_EXTENSION_ID;
    }

    @Override
    public LocalizeValue getName() {
        return VueLocalize.pluginName();
    }

    @Override
    public Image getIcon() {
        return VueIconGroup.vue();
    }

    @Override
    public ModuleExtension<VueModuleExtension> createImmutableExtension(ModuleRootLayer moduleRootLayer) {
        return new VueModuleExtension(getId(), moduleRootLayer);
    }

    @Override
    public MutableModuleExtension<VueModuleExtension> createMutableExtension(ModuleRootLayer moduleRootLayer) {
        return new VueMutableModuleExtension(getId(), moduleRootLayer);
    }
}
