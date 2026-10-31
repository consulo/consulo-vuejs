// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang.expr.psi.impl;

import com.intellij.lang.javascript.psi.JSElementVisitor;
import com.intellij.lang.javascript.psi.JSParameter;
import com.intellij.lang.javascript.psi.impl.JSExpressionImpl;
import consulo.annotation.access.RequiredReadAction;
import consulo.language.ast.ASTNode;
import consulo.language.psi.PsiElement;
import consulo.language.psi.resolve.PsiScopeProcessor;
import consulo.language.psi.resolve.ResolveState;
import consulo.language.psi.util.PsiTreeUtil;
import org.jetbrains.vuejs.lang.expr.psi.VueJSSlotPropsExpression;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class VueJSSlotPropsExpressionImpl extends JSExpressionImpl implements VueJSSlotPropsExpression {
    public VueJSSlotPropsExpressionImpl(ASTNode node) {
        super(node);
    }

    @Override
    protected void accept(JSElementVisitor visitor) {
        visitor.visitJSExpression(this);
    }

    @Override
    @RequiredReadAction
    public List<JSParameter> getParameters() {
        return new ArrayList<>(PsiTreeUtil.findChildrenOfType(this, JSParameter.class));
    }

    @Override
    @RequiredReadAction
    public boolean processDeclarations(PsiScopeProcessor processor, ResolveState state, @Nullable PsiElement lastParent, PsiElement place) {
        for (JSParameter parameter : getParameters()) {
            if (!processor.execute(parameter, state)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public String toString() {
        return "VueJSSlotPropsExpression";
    }
}
