// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang.expr.psi.impl;

import consulo.util.dataholder.Key;
import consulo.language.psi.util.LanguageCachedValueUtil;
import consulo.application.util.CachedValueProvider;
import consulo.application.util.CachedValue;
import com.intellij.lang.javascript.psi.JSElementVisitor;
import com.intellij.lang.javascript.psi.JSObjectLiteralExpression;
import com.intellij.lang.javascript.psi.JSProperty;
import com.intellij.lang.javascript.psi.impl.JSExpressionImpl;
import consulo.annotation.access.RequiredReadAction;
import consulo.document.util.TextRange;
import consulo.language.ast.ASTNode;
import consulo.language.inject.InjectedLanguageManager;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiReference;
import consulo.language.psi.PsiReferenceBase;
import org.jetbrains.vuejs.codeInsight.VueScripts;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The name of a filter of Vue 2 ({@code capitalize} of {@code value | capitalize}): a reference to the member of the
 * {@code filters} option.
 */
public class VueJSFilterReferenceExpressionImpl extends JSExpressionImpl {
    private static final String FILTERS = "filters";

    public VueJSFilterReferenceExpressionImpl(ASTNode node) {
        super(node);
    }

    @Override
    protected void accept(JSElementVisitor visitor) {
        visitor.visitJSExpression(this);
    }

    @Override
    @RequiredReadAction
    public PsiReference getReference() {
        return new PsiReferenceBase<>(this, new TextRange(0, getTextLength()), false) {
            @Nullable
            @Override
            @RequiredReadAction
            public PsiElement resolve() {
                return getFilters().get(getValue());
            }

            @Override
            @RequiredReadAction
            public Object[] getVariants() {
                return getFilters().keySet().toArray();
            }
        };
    }

    @Override
    @RequiredReadAction
    public PsiReference[] getReferences() {
        return new PsiReference[]{getReference()};
    }

    private static final Key<CachedValue<Map<String, PsiElement>>> FILTERS_KEY = Key.create("VueJSFilterReferenceExpression.FILTERS");

    @RequiredReadAction
    private Map<String, PsiElement> getFilters() {
        PsiFile file = InjectedLanguageManager.getInstance(getProject()).getTopLevelFile(this);
        if (!(file instanceof VueFile vueFile)) {
            return Map.of();
        }
        // the filters option of the file itself
        return LanguageCachedValueUtil.getCachedValue(vueFile, FILTERS_KEY,
            () -> CachedValueProvider.Result.create(computeFilters(vueFile), vueFile));
    }

    @RequiredReadAction
    private static Map<String, PsiElement> computeFilters(VueFile vueFile) {
        Map<String, PsiElement> result = new LinkedHashMap<>();
        for (PsiElement content : VueScripts.getScriptContents(vueFile)) {
            JSObjectLiteralExpression options = VueScripts.findOptions(content);
            if (options == null) {
                continue;
            }
            for (JSProperty option : options.getProperties()) {
                if (FILTERS.equals(option.getName()) && option.getValue() instanceof JSObjectLiteralExpression filters) {
                    for (JSProperty filter : filters.getProperties()) {
                        if (filter.getName() != null) {
                            result.putIfAbsent(filter.getName(), filter);
                        }
                    }
                }
            }
        }
        return result;
    }

    @Override
    public String toString() {
        return "VueJSFilterReferenceExpression";
    }
}
