package org.jetbrains.vuejs.lang.expr;

import consulo.annotation.component.ExtensionImpl;

/**
 * @see VueJSLanguageVersion.Kind#FOR
 */
@ExtensionImpl
public class VueJSForLanguageVersion extends VueJSLanguageVersion {
    public VueJSForLanguageVersion() {
        super("VUE_JS_FOR", Kind.FOR);
    }
}
