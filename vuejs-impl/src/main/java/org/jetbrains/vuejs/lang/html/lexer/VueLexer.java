package org.jetbrains.vuejs.lang.html.lexer;

import consulo.xml.lexer.HtmlLexer;
import org.jspecify.annotations.Nullable;

/**
 * The parsing lexer of single-file components: HTML with {@code <script lang="ts">} / {@code <style lang="scss">}
 * embedding the languages of their {@code lang}.
 */
public class VueLexer extends HtmlLexer {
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
