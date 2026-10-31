package org.jetbrains.vuejs.lang.html;

import consulo.language.file.LanguageFileType;
import consulo.test.junit.impl.language.SimpleParsingTest;
import org.junit.jupiter.api.Test;
import org.jspecify.annotations.Nullable;

/**
 * Single-file components: HTML with the languages of {@code <script lang>} / {@code <style lang>} embedded.
 */
public class VueParserTest extends SimpleParsingTest<Object> {
    public VueParserTest() {
        super("parser", "vue");
    }

    @Test
    public void testScriptAndStyleLang(Context context) throws Exception {
        doTest(context, null);
    }

    @Test
    public void testDefaultLanguages(Context context) throws Exception {
        doTest(context, null);
    }

    @Override
    protected LanguageFileType getFileType(Context context, @Nullable Object o) {
        return VueFileType.INSTANCE;
    }
}
