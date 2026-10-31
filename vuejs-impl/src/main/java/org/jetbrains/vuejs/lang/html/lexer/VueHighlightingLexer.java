package org.jetbrains.vuejs.lang.html.lexer;

import consulo.xml.lexer.HtmlHighlightingLexer;
import org.jspecify.annotations.Nullable;

/**
 * The highlighting lexer of single-file components (see {@link VueLexer}).
 */
public class VueHighlightingLexer extends HtmlHighlightingLexer {
    @Override
    protected boolean isLangAttributeSupported() {
        return true;
    }

    @Nullable
    @Override
    protected String getMimeTypeForLang(String lang, boolean style) {
        return VueLangs.getMimeType(lang, style);
    }
}
