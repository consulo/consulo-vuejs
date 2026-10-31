package org.jetbrains.vuejs.lang.html.highlighting;

import consulo.application.Application;
import consulo.language.lexer.Lexer;
import consulo.xml.ide.highlighter.HtmlFileHighlighter;
import org.jetbrains.vuejs.lang.html.lexer.VueHighlightingLexer;

public class VueFileHighlighter extends HtmlFileHighlighter {
    public VueFileHighlighter(Application application) {
        super(application);
    }

    @Override
    public Lexer getHighlightingLexer() {
        return new VueHighlightingLexer();
    }
}
