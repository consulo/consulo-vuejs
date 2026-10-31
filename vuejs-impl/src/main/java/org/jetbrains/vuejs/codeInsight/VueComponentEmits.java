package org.jetbrains.vuejs.codeInsight;

import java.util.Collections;
import consulo.util.dataholder.Key;
import consulo.language.psi.util.LanguageCachedValueUtil;
import consulo.application.util.CachedValueProvider;
import consulo.application.util.CachedValue;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.JSProperty;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import consulo.annotation.access.RequiredReadAction;
import consulo.language.ast.ASTNode;
import consulo.language.ast.IElementType;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiNamedElement;
import consulo.language.psi.resolve.PsiScopeProcessor;
import consulo.language.psi.resolve.ResolveState;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.typescript.language.psi.TypeScriptTypes;
import consulo.util.lang.StringUtil;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The events a component emits (JetBrains: the emits of {@code VueSourceContainer} / {@code VueScriptSetupInfoProvider}):
 * <ul>
 * <li>{@code emits: ['change']} / {@code emits: { change: null }} of the options API,</li>
 * <li>{@code defineEmits(['change'])} / {@code defineEmits({ change: (id) => true })},</li>
 * <li>{@code defineEmits<{ (e: 'change', id: number): void }>()} and {@code defineEmits<{ change: [id: number] }>()},
 * also with an interface or a type alias of the script.</li>
 * </ul>
 */
public final class VueComponentEmits {
    public static final String EMITS = "emits";
    private static final String DEFINE_EMITS = "defineEmits";

    private VueComponentEmits() {
    }

    /**
     * The events by their names.
     */
    @RequiredReadAction
    public static Map<String, PsiElement> getEmits(VueFile vueFile) {
        // the declarations are in the file itself
        return LanguageCachedValueUtil.getCachedValue(vueFile, EMITS_KEY,
            () -> CachedValueProvider.Result.create(computeEmits(vueFile), vueFile));
    }

    private static final Key<CachedValue<Map<String, PsiElement>>> EMITS_KEY = Key.create("VueComponentEmits.EMITS");

    @RequiredReadAction
    private static Map<String, PsiElement> computeEmits(VueFile vueFile) {
        Map<String, PsiElement> result = new LinkedHashMap<>();
        PsiScopeProcessor collector = (element, state) -> {
            if (element instanceof PsiNamedElement named && named.getName() != null) {
                result.putIfAbsent(named.getName(), element);
            }
            return true;
        };
        for (PsiElement content : VueScripts.getScriptContents(vueFile)) {
            processEmits(collector, content);
        }
        return Collections.unmodifiableMap(result);
    }

    @RequiredReadAction
    public static boolean processEmits(PsiScopeProcessor processor, PsiElement scriptContent) {
        if (!VueComponentProps.processDefineModels(processor, scriptContent, true)) {
            return false;
        }
        for (JSCallExpression call : PsiTreeUtil.findChildrenOfType(scriptContent, JSCallExpression.class)) {
            if (call.getMethodExpression() instanceof JSReferenceExpression reference
                && reference.getQualifier() == null
                && DEFINE_EMITS.equals(reference.getReferencedName())) {
                boolean result = call.getArguments().length > 0
                    // the same shapes as props: an array of names or an object of validators
                    ? VueComponentProps.processPropsDeclaration(processor, call.getArguments()[0])
                    : processTypeArguments(processor, call, scriptContent);
                if (!result) {
                    return false;
                }
            }
        }
        JSObjectLiteralExpression options = VueScripts.findOptions(scriptContent);
        if (options != null) {
            for (JSProperty option : options.getProperties()) {
                if (EMITS.equals(option.getName()) && !VueComponentProps.processPropsDeclaration(processor, option.getValue())) {
                    return false;
                }
            }
        }
        return true;
    }

    @RequiredReadAction
    private static boolean processTypeArguments(PsiScopeProcessor processor, JSCallExpression call, PsiElement scriptContent) {
        ASTNode typeArguments = call.getNode().findChildByType(TypeScriptTypes.TYPE_ARGUMENTS);
        if (typeArguments == null) {
            return true;
        }
        for (ASTNode type = typeArguments.getFirstChildNode(); type != null; type = type.getTreeNext()) {
            IElementType elementType = type.getElementType();
            PsiElement owner = null;
            if (elementType == TypeScriptTypes.OBJECT_TYPE) {
                owner = type.getPsi();
            }
            else if (elementType == TypeScriptTypes.TYPE_REFERENCE) {
                owner = VueComponentProps.findTypeDeclaration(scriptContent, type.getText().trim());
            }
            if (owner != null) {
                return processCallSignatures(processor, owner) && VueComponentProps.processMembers(processor, owner);
            }
        }
        return true;
    }

    /**
     * {@code (e: 'change', id: number): void}: the event is the string literal type of the first parameter.
     */
    @RequiredReadAction
    private static boolean processCallSignatures(PsiScopeProcessor processor, PsiElement owner) {
        for (ASTNode member = owner.getNode().getFirstChildNode(); member != null; member = member.getTreeNext()) {
            if (member.getElementType() != TypeScriptTypes.CALL_SIGNATURE_MEMBER) {
                continue;
            }
            ASTNode literalType = findFirstLiteralType(member);
            PsiElement literal = literalType != null ? literalType.getPsi() : null;
            if (literal == null) {
                continue;
            }
            String name = StringUtil.unquoteString(literal.getText().trim());
            if (!name.isEmpty() && !processor.execute(new VueImplicitElement(name, literal), ResolveState.initial())) {
                return false;
            }
        }
        return true;
    }

    @Nullable
    private static ASTNode findFirstLiteralType(ASTNode node) {
        for (ASTNode child = node.getFirstChildNode(); child != null; child = child.getTreeNext()) {
            if (child.getElementType() == TypeScriptTypes.LITERAL_TYPE) {
                return child;
            }
            ASTNode found = findFirstLiteralType(child);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
