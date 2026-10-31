// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang.expr.psi.impl;

import com.intellij.lang.javascript.psi.JSElementVisitor;
import com.intellij.lang.javascript.psi.impl.JSExpressionImpl;
import consulo.language.ast.ASTNode;

/**
 * A filter of Vue 2 ({@code value | capitalize('a')}) or its arguments.
 */
public class VueJSFilterExpressionImpl extends JSExpressionImpl {
    public VueJSFilterExpressionImpl(ASTNode node) {
        super(node);
    }

    @Override
    protected void accept(JSElementVisitor visitor) {
        visitor.visitJSExpression(this);
    }

    @Override
    public String toString() {
        return "VueJSFilterExpression:" + getNode().getElementType();
    }
}
