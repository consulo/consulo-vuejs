// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang.expr.psi.impl;

import com.intellij.lang.javascript.psi.JSElementVisitor;
import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSParenthesizedExpression;
import com.intellij.lang.javascript.psi.JSVarStatement;
import com.intellij.lang.javascript.psi.JSVariable;
import com.intellij.lang.javascript.psi.impl.JSExpressionImpl;
import consulo.annotation.access.RequiredReadAction;
import consulo.language.ast.ASTNode;
import consulo.language.psi.PsiElement;
import consulo.language.psi.resolve.PsiScopeProcessor;
import consulo.language.psi.resolve.ResolveState;
import consulo.language.psi.util.PsiTreeUtil;
import org.jetbrains.vuejs.lang.expr.psi.VueJSVForExpression;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class VueJSVForExpressionImpl extends JSExpressionImpl implements VueJSVForExpression {
    public VueJSVForExpressionImpl(ASTNode node) {
        super(node);
    }

    @Override
    protected void accept(JSElementVisitor visitor) {
        visitor.visitJSExpression(this);
    }

    @Override
    @RequiredReadAction
    public List<JSVariable> getVariables() {
        PsiElement first = getFirstChild();
        if (first instanceof JSParenthesizedExpression) {
            first = PsiTreeUtil.getChildOfType(first, JSVarStatement.class);
        }
        List<JSVariable> result = new ArrayList<>();
        if (first instanceof JSVarStatement statement) {
            result.addAll(PsiTreeUtil.getChildrenOfTypeAsList(statement, JSVariable.class));
        }
        return result;
    }

    @Nullable
    @Override
    @RequiredReadAction
    public JSExpression getCollectionExpression() {
        PsiElement last = getLastChild();
        while (last != null && !(last instanceof JSExpression)) {
            last = last.getPrevSibling();
        }
        return last instanceof JSExpression expression && !(last instanceof JSParenthesizedExpression) ? expression : null;
    }

    @Override
    @RequiredReadAction
    public boolean processDeclarations(PsiScopeProcessor processor, ResolveState state, @Nullable PsiElement lastParent, PsiElement place) {
        for (JSVariable variable : getVariables()) {
            if (!processor.execute(variable, state)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public String toString() {
        return "VueJSVForExpression";
    }
}
