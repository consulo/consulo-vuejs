package org.jetbrains.vuejs.lang.expr;

import consulo.annotation.component.ExtensionImpl;

/**
 * @see VueJSLanguageVersion.Kind#SLOT_PROPS
 */
@ExtensionImpl
public class VueJSSlotPropsLanguageVersion extends VueJSLanguageVersion {
    public VueJSSlotPropsLanguageVersion() {
        super("VUE_JS_SLOT_PROPS", Kind.SLOT_PROPS);
    }
}
