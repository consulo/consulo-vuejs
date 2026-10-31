package org.jetbrains.vuejs.lang.html.highlighting;

import consulo.annotation.component.ExtensionImpl;
import consulo.application.Application;
import consulo.language.Language;
import consulo.language.editor.highlight.SingleLazyInstanceSyntaxHighlighterFactory;
import consulo.language.editor.highlight.SyntaxHighlighter;
import org.jetbrains.vuejs.lang.html.VueLanguage;

@ExtensionImpl
public class VueSyntaxHighlighterFactory extends SingleLazyInstanceSyntaxHighlighterFactory {
    @Override
    protected SyntaxHighlighter createHighlighter() {
        return new VueFileHighlighter(Application.get());
    }

    @Override
    public Language getLanguage() {
        return VueLanguage.INSTANCE;
    }
}
