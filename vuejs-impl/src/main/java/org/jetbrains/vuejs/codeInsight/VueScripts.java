package org.jetbrains.vuejs.codeInsight;

import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import consulo.annotation.access.RequiredReadAction;
import consulo.javascript.ecmascript.psi.ES6ExportDefaultAssignment;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiWhiteSpace;
import consulo.language.psi.resolve.PsiScopeProcessor;
import consulo.language.psi.resolve.ResolveState;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.xml.language.psi.XmlDocument;
import consulo.xml.language.psi.XmlElement;
import consulo.xml.language.psi.XmlTag;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The {@code <script>} / {@code <script setup>} blocks of a single-file component.
 */
public final class VueScripts {
    private VueScripts() {
    }

    /**
     * The embedded JavaScript / TypeScript of the top-level {@code <script>} tags.
     */
    @RequiredReadAction
    public static List<PsiElement> getScriptContents(VueFile vueFile) {
        List<PsiElement> result = new ArrayList<>();
        XmlDocument document = vueFile.getDocument();
        if (document == null) {
            return result;
        }
        for (XmlTag tag : PsiTreeUtil.getChildrenOfTypeAsList(document, XmlTag.class)) {
            if (!"script".equals(tag.getName())) {
                continue;
            }
            for (PsiElement content : tag.getChildren()) {
                if (!(content instanceof XmlElement) && !(content instanceof PsiWhiteSpace)) {
                    result.add(content);
                }
            }
        }
        return result;
    }

    /**
     * The top-level declarations of a script.
     */
    @RequiredReadAction
    public static boolean processStatements(PsiScopeProcessor processor, PsiElement scriptContent, PsiElement place) {
        if (scriptContent instanceof JSElement) {
            // TypeScript: TypeScriptEmbeddedContentImpl
            return scriptContent.processDeclarations(processor, ResolveState.initial(), null, place);
        }
        // JavaScript: a plain lazy-parseable element holding the statements
        for (PsiElement statement = scriptContent.getFirstChild(); statement != null; statement = statement.getNextSibling()) {
            if (statement instanceof JSElement && !statement.processDeclarations(processor, ResolveState.initial(), null, place)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The options of an options API component: {@code export default { ... }} or
     * {@code export default defineComponent({ ... })}.
     */
    @Nullable
    @RequiredReadAction
    public static JSObjectLiteralExpression findOptions(PsiElement scriptContent) {
        // a descendant: TypeScript wraps the top-level statements
        ES6ExportDefaultAssignment exportDefault = PsiTreeUtil.findChildOfType(scriptContent, ES6ExportDefaultAssignment.class);
        if (exportDefault == null) {
            return null;
        }
        JSExpression expression = exportDefault.getExpression();
        if (expression instanceof JSCallExpression call && call.getArguments().length > 0) {
            expression = call.getArguments()[0];
        }
        return expression instanceof JSObjectLiteralExpression objectLiteral ? objectLiteral : null;
    }
}
