package org.jetbrains.vuejs.module.extension;

import consulo.module.content.layer.ModuleRootLayer;
import consulo.module.content.layer.extension.ModuleExtensionBase;

/**
 * The Vue.js support of a module (a sub-extension of Web, which brings the browser libraries): enabled by the
 * generators, on import and from the editor notification when the {@code package.json} depends on Vue.js
 * ({@link VueNpmModuleExtensionDetector}).
 */
public class VueModuleExtension extends ModuleExtensionBase<VueModuleExtension> {
    public static final String ID = "vuejs";

    public VueModuleExtension(String id, ModuleRootLayer moduleRootLayer) {
        super(id, moduleRootLayer);
    }
}
