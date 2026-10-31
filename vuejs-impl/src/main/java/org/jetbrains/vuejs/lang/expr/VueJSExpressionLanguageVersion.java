package org.jetbrains.vuejs.lang.expr;

import consulo.annotation.component.ExtensionImpl;

/**
 * @see VueJSLanguageVersion.Kind#EXPRESSION
 */
@ExtensionImpl
public class VueJSExpressionLanguageVersion extends VueJSLanguageVersion {
    public VueJSExpressionLanguageVersion() {
        super("VUE_JS", Kind.EXPRESSION);
    }
}
