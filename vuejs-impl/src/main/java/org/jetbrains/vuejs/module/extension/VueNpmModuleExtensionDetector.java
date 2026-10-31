package org.jetbrains.vuejs.module.extension;

import consulo.annotation.component.ExtensionImpl;
import consulo.nodejs.packages.detect.NpmModuleExtensionDetector;
import consulo.nodejs.packages.detect.NpmModuleExtensions;
import consulo.virtualFileSystem.VirtualFile;

import java.util.Set;

/**
 * Vue.js is used by a module when its {@code package.json} depends on {@code vue} (JetBrains: the
 * {@code enable-when} {@code node-packages} of its context web-types).
 */
@ExtensionImpl
public class VueNpmModuleExtensionDetector implements NpmModuleExtensionDetector {
    @Override
    public String getExtensionId() {
        return VueModuleExtension.ID;
    }

    @Override
    public Set<String> getPackageNames() {
        return Set.of("vue", "nuxt");
    }

    /**
     * The {@code package.json} and the single-file components.
     */
    @Override
    public boolean isRelevantFile(VirtualFile file) {
        return NpmModuleExtensions.PACKAGE_JSON.equals(file.getName()) || "vue".equals(file.getExtension());
    }
}
