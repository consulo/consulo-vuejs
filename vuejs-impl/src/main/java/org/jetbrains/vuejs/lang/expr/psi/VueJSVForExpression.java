// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang.expr.psi;

import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSVariable;
import consulo.annotation.access.RequiredReadAction;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * {@code v-for="(item, index) in items"}.
 */
public interface VueJSVForExpression extends JSExpression {
    @RequiredReadAction
    List<JSVariable> getVariables();

    @Nullable
    @RequiredReadAction
    JSExpression getCollectionExpression();
}
