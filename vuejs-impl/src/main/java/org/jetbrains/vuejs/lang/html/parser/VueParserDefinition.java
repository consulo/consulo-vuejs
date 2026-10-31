package org.jetbrains.vuejs.lang.html.parser;

import consulo.annotation.component.ExtensionImpl;
import consulo.language.Language;
import consulo.language.ast.IFileElementType;
import consulo.language.file.FileViewProvider;
import consulo.language.lexer.Lexer;
import consulo.language.psi.PsiFile;
import consulo.language.version.LanguageVersion;
import consulo.xml.lang.html.HTMLParserDefinition;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jetbrains.vuejs.lang.html.VueLanguage;
import org.jetbrains.vuejs.lang.html.lexer.VueLexer;

/**
 * Single-file components are parsed by the HTML parser with the {@link VueLexer}.
 */
@ExtensionImpl
public class VueParserDefinition extends HTMLParserDefinition {
    @Override
    public Language getLanguage() {
        return VueLanguage.INSTANCE;
    }

    @Override
    public Lexer createLexer(LanguageVersion languageVersion) {
        return new VueLexer();
    }

    @Override
    public IFileElementType getFileNodeType() {
        return VueFileElementType.INSTANCE;
    }

    @Override
    public PsiFile createFile(FileViewProvider viewProvider) {
        return new VueFile(viewProvider);
    }
}
