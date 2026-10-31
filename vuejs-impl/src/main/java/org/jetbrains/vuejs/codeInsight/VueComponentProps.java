package org.jetbrains.vuejs.codeInsight;

import java.util.Collections;
import consulo.util.dataholder.Key;
import consulo.language.psi.util.LanguageCachedValueUtil;
import consulo.application.util.CachedValueProvider;
import consulo.application.util.CachedValue;
import com.intellij.lang.javascript.psi.JSArrayLiteralExpression;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSLiteralExpression;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.JSProperty;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSVariable;
import consulo.annotation.access.RequiredReadAction;
import consulo.language.ast.ASTNode;
import consulo.language.ast.IElementType;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiNamedElement;
import consulo.language.psi.resolve.PsiScopeProcessor;
import consulo.language.psi.resolve.ResolveState;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.typescript.language.psi.TypeScriptTypes;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The props of a component (JetBrains: the props of {@code VueSourceContainer} / {@code VueScriptSetupInfoProvider}):
 * <ul>
 * <li>{@code props: { title: String }} / {@code props: ['title']} of the options API,</li>
 * <li>{@code defineProps({ ... })} / {@code defineProps([...])}, also inside {@code withDefaults(...)},</li>
 * <li>{@code defineProps<{ title: string }>()} and {@code defineProps<Props>()} with an interface or a type alias
 * of the script.</li>
 * </ul>
 */
public final class VueComponentProps {
    public static final String PROPS = "props";
    private static final String DEFINE_PROPS = "defineProps";
    private static final String DEFINE_MODEL = "defineModel";
    private static final String MODEL_VALUE = "modelValue";

    private VueComponentProps() {
    }

    /**
     * The props by their names.
     */
    @RequiredReadAction
    public static Map<String, PsiElement> getProps(VueFile vueFile) {
        // the declarations are in the file itself
        return LanguageCachedValueUtil.getCachedValue(vueFile, PROPS_KEY,
            () -> CachedValueProvider.Result.create(computeProps(vueFile), vueFile));
    }

    private static final Key<CachedValue<Map<String, PsiElement>>> PROPS_KEY = Key.create("VueComponentProps.PROPS");

    @RequiredReadAction
    private static Map<String, PsiElement> computeProps(VueFile vueFile) {
        Map<String, PsiElement> result = new LinkedHashMap<>();
        PsiScopeProcessor collector = (element, state) -> {
            if (element instanceof PsiNamedElement named && named.getName() != null) {
                result.putIfAbsent(named.getName(), element);
            }
            return true;
        };
        for (PsiElement content : VueScripts.getScriptContents(vueFile)) {
            processProps(collector, content);
        }
        return Collections.unmodifiableMap(result);
    }

    @RequiredReadAction
    public static boolean processProps(PsiScopeProcessor processor, PsiElement scriptContent) {
        if (!processDefineModels(processor, scriptContent, false)) {
            return false;
        }
        for (JSCallExpression call : PsiTreeUtil.findChildrenOfType(scriptContent, JSCallExpression.class)) {
            if (call.getMethodExpression() instanceof JSReferenceExpression reference
                && reference.getQualifier() == null
                && DEFINE_PROPS.equals(reference.getReferencedName())) {
                boolean result = call.getArguments().length > 0
                    ? processPropsDeclaration(processor, call.getArguments()[0])
                    : processTypeArguments(processor, call, scriptContent);
                if (!result) {
                    return false;
                }
            }
        }
        JSObjectLiteralExpression options = VueScripts.findOptions(scriptContent);
        if (options != null) {
            for (JSProperty option : options.getProperties()) {
                if (PROPS.equals(option.getName()) && !processPropsDeclaration(processor, option.getValue())) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * {@code defineModel()} / {@code defineModel('title', { ... })} (Vue 3.4): the prop {@code modelValue} /
     * {@code title}, or (for the emits) the event {@code update:modelValue} / {@code update:title}.
     */
    @RequiredReadAction
    static boolean processDefineModels(PsiScopeProcessor processor, PsiElement scriptContent, boolean events) {
        for (JSCallExpression call : PsiTreeUtil.findChildrenOfType(scriptContent, JSCallExpression.class)) {
            if (call.getMethodExpression() instanceof JSReferenceExpression reference
                && reference.getQualifier() == null
                && DEFINE_MODEL.equals(reference.getReferencedName())) {
                JSExpression[] arguments = call.getArguments();
                String name = MODEL_VALUE;
                PsiElement source = call;
                if (arguments.length > 0 && arguments[0] instanceof JSLiteralExpression literal && literal.isQuotedLiteral()
                    && literal.getStringValue() != null) {
                    name = literal.getStringValue();
                    source = literal;
                }
                if (!processor.execute(new VueImplicitElement(events ? "update:" + name : name, source), ResolveState.initial())) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * The props of an object ({@code { title: String }}) or an array of names ({@code ['title']}).
     */
    @RequiredReadAction
    static boolean processPropsDeclaration(PsiScopeProcessor processor, @Nullable JSExpression props) {
        if (props instanceof JSObjectLiteralExpression objectLiteral) {
            return processMembers(processor, objectLiteral);
        }
        if (props instanceof JSArrayLiteralExpression array) {
            for (JSExpression element : array.getExpressions()) {
                if (element instanceof JSLiteralExpression literal && literal.isQuotedLiteral()) {
                    String name = literal.getStringValue();
                    if (name != null && !name.isEmpty()
                        && !processor.execute(new VueImplicitElement(name, literal), ResolveState.initial())) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * {@code defineProps<{ title: string }>()} / {@code defineProps<Props>()}.
     */
    @RequiredReadAction
    private static boolean processTypeArguments(PsiScopeProcessor processor, JSCallExpression call, PsiElement scriptContent) {
        ASTNode typeArguments = call.getNode().findChildByType(TypeScriptTypes.TYPE_ARGUMENTS);
        if (typeArguments == null) {
            return true;
        }
        for (ASTNode type = typeArguments.getFirstChildNode(); type != null; type = type.getTreeNext()) {
            IElementType elementType = type.getElementType();
            if (elementType == TypeScriptTypes.OBJECT_TYPE) {
                PsiElement objectType = type.getPsi();
                return objectType == null || processMembers(processor, objectType);
            }
            if (elementType == TypeScriptTypes.TYPE_REFERENCE) {
                PsiElement declaration = findTypeDeclaration(scriptContent, type.getText().trim());
                return declaration == null || processMembers(processor, declaration);
            }
        }
        return true;
    }

    /**
     * An interface ({@code interface Props {}}) or a type alias of an object type ({@code type Props = {}}) of the
     * script.
     */
    @Nullable
    @RequiredReadAction
    static PsiElement findTypeDeclaration(PsiElement scriptContent, String name) {
        for (PsiElement element : PsiTreeUtil.findChildrenOfType(scriptContent, PsiNamedElement.class)) {
            IElementType elementType = element.getNode().getElementType();
            if ((elementType == TypeScriptTypes.INTERFACE_DECLARATION || elementType == TypeScriptTypes.TYPE_ALIAS_DECLARATION)
                && name.equals(((PsiNamedElement) element).getName())) {
                if (elementType == TypeScriptTypes.TYPE_ALIAS_DECLARATION) {
                    ASTNode objectType = element.getNode().findChildByType(TypeScriptTypes.OBJECT_TYPE);
                    return objectType != null ? objectType.getPsi() : null;
                }
                return element;
            }
        }
        return null;
    }

    /**
     * The members of an object literal, an object type or an interface: {@code JSProperty}, or {@code JSVariable} for
     * the (stubbed) property signatures of TypeScript interfaces.
     */
    @RequiredReadAction
    static boolean processMembers(PsiScopeProcessor processor, PsiElement owner) {
        for (PsiElement member = owner.getFirstChild(); member != null; member = member.getNextSibling()) {
            if ((member instanceof JSProperty || member instanceof JSVariable) && !processor.execute(member, ResolveState.initial())) {
                return false;
            }
        }
        return true;
    }
}
