package org.jetbrains.vuejs.inspections;

import consulo.language.editor.inspection.LocalInspectionTool;
import consulo.language.editor.rawHighlight.HighlightDisplayLevel;
import consulo.localize.LocalizeValue;
import consulo.vuejs.localize.VueLocalize;

/**
 * The group, level and enablement of the Vue inspections.
 */
public abstract class VueInspectionBase extends LocalInspectionTool {
    @Override
    public LocalizeValue getGroupDisplayName() {
        return VueLocalize.vueInspectionGroupName();
    }

    @Override
    public HighlightDisplayLevel getDefaultLevel() {
        return HighlightDisplayLevel.WARNING;
    }

    @Override
    public boolean isEnabledByDefault() {
        return true;
    }
}
