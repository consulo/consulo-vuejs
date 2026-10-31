// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang.expr.psi;

import com.intellij.lang.javascript.psi.JSExpression;
import com.intellij.lang.javascript.psi.JSParameter;
import consulo.annotation.access.RequiredReadAction;

import java.util.List;

/**
 * The props of a slot: {@code v-slot="{ item }"}, {@code #name="props"}, {@code slot-scope="props"}.
 */
public interface VueJSSlotPropsExpression extends JSExpression {
    /**
     * The parameters, including the ones of destructuring.
     */
    @RequiredReadAction
    List<JSParameter> getParameters();
}
