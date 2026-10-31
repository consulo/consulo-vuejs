package org.jetbrains.vuejs.lang.expr;

import consulo.javascript.language.JavaScriptFileType;
import consulo.language.file.LanguageFileType;
import consulo.language.version.LanguageVersion;
import consulo.test.junit.impl.language.SimpleParsingTest;
import consulo.virtualFileSystem.fileType.FileType;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.Objects;

/**
 * The Vue expressions of templates, per kind of value.
 */
public class VueJSParserTest extends SimpleParsingTest<VueJSLanguageVersion.Kind> {
    public VueJSParserTest() {
        super("expr", "js");
    }

    @Test
    public void testInterpolation(Context context) throws Exception {
        doTest(context, VueJSLanguageVersion.Kind.EXPRESSION);
    }

    @Test
    public void testObjectLiteral(Context context) throws Exception {
        doTest(context, VueJSLanguageVersion.Kind.EXPRESSION);
    }

    @Test
    public void testFilters(Context context) throws Exception {
        doTest(context, VueJSLanguageVersion.Kind.EXPRESSION);
    }

    @Test
    public void testFilterInParentheses(Context context) throws Exception {
        doTest(context, VueJSLanguageVersion.Kind.EXPRESSION);
    }

    @Test
    public void testStatementsNotAllowed(Context context) throws Exception {
        doTest(context, VueJSLanguageVersion.Kind.EXPRESSION);
    }

    @Test
    public void testOnStatements(Context context) throws Exception {
        doTest(context, VueJSLanguageVersion.Kind.ON);
    }

    @Test
    public void testFor(Context context) throws Exception {
        doTest(context, VueJSLanguageVersion.Kind.FOR);
    }

    @Test
    public void testForWithIndex(Context context) throws Exception {
        doTest(context, VueJSLanguageVersion.Kind.FOR);
    }

    @Test
    public void testForOf(Context context) throws Exception {
        doTest(context, VueJSLanguageVersion.Kind.FOR);
    }

    @Test
    public void testSlotProps(Context context) throws Exception {
        doTest(context, VueJSLanguageVersion.Kind.SLOT_PROPS);
    }

    @Test
    public void testSlotPropsDestructuring(Context context) throws Exception {
        doTest(context, VueJSLanguageVersion.Kind.SLOT_PROPS);
    }

    @Override
    protected LanguageFileType getFileType(Context context, VueJSLanguageVersion.@Nullable Kind kind) {
        return JavaScriptFileType.INSTANCE;
    }

    @Override
    protected LanguageVersion resolveLanguageVersion(Context context, VueJSLanguageVersion.@Nullable Kind kind, FileType fileType) {
        return VueJSLanguageVersion.getInstance(Objects.requireNonNull(kind));
    }
}
