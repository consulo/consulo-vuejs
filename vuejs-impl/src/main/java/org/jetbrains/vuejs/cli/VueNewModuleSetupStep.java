package org.jetbrains.vuejs.cli;

import consulo.disposer.Disposable;
import consulo.nodejs.newProjectOrModule.NodeJSNewModuleSetupStep;
import consulo.ui.CheckBox;
import consulo.ui.annotation.RequiredUIAccess;
import consulo.ui.util.FormBuilder;
import consulo.vuejs.localize.VueLocalize;
import org.jspecify.annotations.Nullable;

/**
 * The Node.js bundle and the {@code create-vue} features of a new Vue.js module.
 */
public class VueNewModuleSetupStep extends NodeJSNewModuleSetupStep<VueNewModuleContext> {
    @Nullable
    private CheckBox myTypeScript;
    @Nullable
    private CheckBox myRouter;
    @Nullable
    private CheckBox myPinia;
    @Nullable
    private CheckBox myEslint;

    public VueNewModuleSetupStep(VueNewModuleContext context) {
        super(context);
    }

    @RequiredUIAccess
    @Override
    protected void extend(FormBuilder builder, Disposable uiDisposable) {
        super.extend(builder, uiDisposable);
        builder.addBottom(myTypeScript = CheckBox.create(VueLocalize.vueProjectGeneratorTypescript()));
        builder.addBottom(myRouter = CheckBox.create(VueLocalize.vueProjectGeneratorRouter()));
        builder.addBottom(myPinia = CheckBox.create(VueLocalize.vueProjectGeneratorPinia()));
        builder.addBottom(myEslint = CheckBox.create(VueLocalize.vueProjectGeneratorEslint()));
    }

    @Override
    public void onStepLeave(VueNewModuleContext context) {
        super.onStepLeave(context);
        context.setFeatures(isSelected(myTypeScript), isSelected(myRouter), isSelected(myPinia), isSelected(myEslint));
    }

    private static boolean isSelected(@Nullable CheckBox checkBox) {
        return checkBox != null && Boolean.TRUE.equals(checkBox.getValue());
    }
}
