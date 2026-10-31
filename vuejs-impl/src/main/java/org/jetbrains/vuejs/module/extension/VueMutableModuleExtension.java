package org.jetbrains.vuejs.module.extension;

import consulo.disposer.Disposable;
import consulo.module.content.layer.ModuleRootLayer;
import consulo.module.extension.MutableModuleExtension;
import consulo.ui.Component;
import consulo.ui.annotation.RequiredUIAccess;
import org.jspecify.annotations.Nullable;

public class VueMutableModuleExtension extends VueModuleExtension implements MutableModuleExtension<VueModuleExtension> {
    public VueMutableModuleExtension(String id, ModuleRootLayer moduleRootLayer) {
        super(id, moduleRootLayer);
    }

    @Nullable
    @Override
    @RequiredUIAccess
    public Component createConfigurationComponent(Disposable disposable, Runnable runnable) {
        return null;
    }

    @Override
    public void setEnabled(boolean val) {
        myIsEnabled = val;
    }

    @Override
    public boolean isModified(VueModuleExtension originalExtension) {
        return myIsEnabled != originalExtension.isEnabled();
    }
}
