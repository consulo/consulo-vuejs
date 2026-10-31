package org.jetbrains.vuejs.codeInsight;

import com.intellij.lang.javascript.psi.JSArrayLiteralExpression;
import com.intellij.lang.javascript.psi.JSCallExpression;
import com.intellij.lang.javascript.psi.JSElement;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSFunction;
import com.intellij.lang.javascript.psi.JSLiteralExpression;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.JSProperty;
import com.intellij.lang.javascript.psi.JSReferenceExpression;
import com.intellij.lang.javascript.psi.JSReturnStatement;
import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.javascript.psi.resolve.JSContextDeclarationsProvider;
import consulo.language.inject.InjectedLanguageManager;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiLanguageInjectionHost;
import consulo.language.psi.resolve.PsiScopeProcessor;
import consulo.language.psi.resolve.ResolveState;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.util.lang.Pair;
import consulo.xml.language.psi.XmlAttribute;
import consulo.xml.language.psi.XmlAttributeValue;
import consulo.xml.language.psi.XmlTag;
import org.jetbrains.vuejs.lang.expr.VueJSLanguageVersion;
import org.jetbrains.vuejs.lang.expr.psi.VueJSSlotPropsExpression;
import org.jetbrains.vuejs.lang.expr.psi.VueJSVForExpression;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * What the expressions of a template see (JetBrains: {@code VueTemplateScopesProvider} and the component's
 * {@code VueContainer} members):
 * <ul>
 * <li>the variables of {@code v-for} and the props of slots of the enclosing tags,</li>
 * <li>the top-level declarations of the component's {@code <script setup>} / {@code <script>},</li>
 * <li>the {@code props}, {@code data()}, {@code computed}, {@code methods}, {@code inject} and {@code setup()} of an
 * options API component ({@code export default { ... }} or {@code export default defineComponent({ ... })}).</li>
 * </ul>
 */
@ExtensionImpl
public class VueContextDeclarationsProvider implements JSContextDeclarationsProvider {
    public static final String EVENT_VARIABLE = "$event";
    private static final List<String> INSTANCE_MEMBERS = List.of(
        // VUE_INSTANCE_PROPERTIES
        "$el", "$options", "$parent", "$root", "$children", "$refs", "$slots", "$scopedSlots", "$isServer", "$data", "$props",
        "$ssrContext", "$vnode", "$attrs", "$listeners",
        // VUE_INSTANCE_METHODS
        "$mount", "$forceUpdate", "$destroy", "$set", "$delete", "$watch", "$on", "$once", "$off", "$emit", "$nextTick", "$createElement");

    private static final Set<String> MEMBER_PROPERTIES = Set.of("computed", "methods", "inject");
    private static final Set<String> RETURNING_FUNCTIONS = Set.of("data", "setup");

    @Override
    @RequiredReadAction
    public boolean processDeclarations(PsiScopeProcessor processor, PsiFile jsFile, PsiElement context, PsiElement place) {
        PsiFile hostFile = context.getContainingFile();
        if (jsFile instanceof VueFile) {
            // a script of the component: the auto-imports of Nuxt
            return processNamed(processor, NuxtAutoImports.getAutoImports(jsFile.getProject()));
        }
        if (!(hostFile instanceof VueFile vueFile) || !(jsFile.getLanguageVersion() instanceof VueJSLanguageVersion)) {
            return true;
        }
        if (!processTemplateScopes(processor, context, place)) {
            return false;
        }
        if (!processComponent(processor, vueFile, place)) {
            return false;
        }
        return processInstanceProperties(processor, (VueJSLanguageVersion) jsFile.getLanguageVersion(), context)
            && processNamed(processor, NuxtAutoImports.getAutoImports(jsFile.getProject()));
    }

    private static boolean processNamed(PsiScopeProcessor processor, java.util.Map<String, PsiElement> declarations) {
        for (PsiElement declaration : declarations.values()) {
            if (!processor.execute(declaration, ResolveState.initial())) {
                return false;
            }
        }
        return true;
    }

    /**
     * The properties / methods of the component instance (JetBrains: {@code VUE_INSTANCE_PROPERTIES} /
     * {@code VUE_INSTANCE_METHODS} of {@code VueInstanceOwner}) and {@code $event} of {@code v-on}.
     */
    private static boolean processInstanceProperties(PsiScopeProcessor processor, VueJSLanguageVersion version, PsiElement context) {
        if (version.getKind() == VueJSLanguageVersion.Kind.ON
            && !processor.execute(new VueImplicitElement(EVENT_VARIABLE, context), ResolveState.initial())) {
            return false;
        }
        for (String name : INSTANCE_MEMBERS) {
            if (!processor.execute(new VueImplicitElement(name, context), ResolveState.initial())) {
                return false;
            }
        }
        return true;
    }

    @RequiredReadAction
    private static boolean processTemplateScopes(PsiScopeProcessor processor, PsiElement context, PsiElement place) {
        InjectedLanguageManager injectedLanguageManager = InjectedLanguageManager.getInstance(context.getProject());
        for (XmlTag tag = PsiTreeUtil.getParentOfType(context, XmlTag.class); tag != null; tag = tag.getParentTag()) {
            for (XmlAttribute attribute : tag.getAttributes()) {
                VueJSLanguageVersion.Kind kind = VueInjector.getKind(attribute);
                if (kind != VueJSLanguageVersion.Kind.FOR && kind != VueJSLanguageVersion.Kind.SLOT_PROPS) {
                    continue;
                }
                XmlAttributeValue value = attribute.getValueElement();
                if (!(value instanceof PsiLanguageInjectionHost) || value == context) {
                    // the value's own declarations are walked by the JavaScript resolve
                    continue;
                }
                List<Pair<PsiElement, consulo.document.util.TextRange>> injected = injectedLanguageManager.getInjectedPsiFiles(value);
                if (injected == null) {
                    continue;
                }
                for (Pair<PsiElement, consulo.document.util.TextRange> pair : injected) {
                    for (JSElement declarations : PsiTreeUtil.findChildrenOfAnyType(pair.getFirst(), VueJSVForExpression.class,
                        VueJSSlotPropsExpression.class)) {
                        if (!declarations.processDeclarations(processor, ResolveState.initial(), null, place)) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    @RequiredReadAction
    private static boolean processComponent(PsiScopeProcessor processor, VueFile vueFile, PsiElement place) {
        for (PsiElement content : VueScripts.getScriptContents(vueFile)) {
            if (!VueScripts.processStatements(processor, content, place) || !VueComponentProps.processProps(processor, content)) {
                return false;
            }
            JSObjectLiteralExpression options = VueScripts.findOptions(content);
            if (options != null && !processOptions(processor, options)) {
                return false;
            }
        }
        return true;
    }

    @RequiredReadAction
    private static boolean processOptions(PsiScopeProcessor processor, JSObjectLiteralExpression options) {
        for (JSProperty option : options.getProperties()) {
            String name = option.getName();
            if (name == null) {
                continue;
            }
            if (MEMBER_PROPERTIES.contains(name)) {
                if (option.getValue() instanceof JSObjectLiteralExpression members && !processProperties(processor, members)) {
                    return false;
                }
            }
            else if (RETURNING_FUNCTIONS.contains(name)) {
                JSFunction function = option instanceof JSFunction f ? f : PsiTreeUtil.findChildOfType(option, JSFunction.class);
                if (function == null) {
                    continue;
                }
                for (JSReturnStatement returnStatement : PsiTreeUtil.findChildrenOfType(function, JSReturnStatement.class)) {
                    if (PsiTreeUtil.getParentOfType(returnStatement, JSFunction.class) == function
                        && returnStatement.getExpression() instanceof JSObjectLiteralExpression returned
                        && !processProperties(processor, returned)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    @RequiredReadAction
    private static boolean processProperties(PsiScopeProcessor processor, JSObjectLiteralExpression objectLiteral) {
        for (JSProperty property : objectLiteral.getProperties()) {
            if (!processor.execute(property, ResolveState.initial())) {
                return false;
            }
        }
        return true;
    }
}
