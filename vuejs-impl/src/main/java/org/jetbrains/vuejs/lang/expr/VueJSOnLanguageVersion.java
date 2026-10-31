package org.jetbrains.vuejs.lang.expr;

import consulo.annotation.component.ExtensionImpl;

/**
 * @see VueJSLanguageVersion.Kind#ON
 */
@ExtensionImpl
public class VueJSOnLanguageVersion extends VueJSLanguageVersion {
    public VueJSOnLanguageVersion() {
        super("VUE_JS_ON", Kind.ON);
    }
}
