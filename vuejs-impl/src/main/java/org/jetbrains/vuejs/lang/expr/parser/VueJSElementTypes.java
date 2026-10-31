// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.lang.expr.parser;

import consulo.javascript.language.JavaScriptLanguage;
import consulo.language.ast.ElementTypeAsPsiFactory;
import consulo.language.ast.IElementType;
import org.jetbrains.vuejs.lang.expr.psi.impl.VueJSFilterExpressionImpl;
import org.jetbrains.vuejs.lang.expr.psi.impl.VueJSFilterReferenceExpressionImpl;
import org.jetbrains.vuejs.lang.expr.psi.impl.VueJSSlotPropsExpressionImpl;
import org.jetbrains.vuejs.lang.expr.psi.impl.VueJSVForExpressionImpl;

public interface VueJSElementTypes {
    IElementType V_FOR_EXPRESSION =
        new ElementTypeAsPsiFactory("VUE_JS:V_FOR_EXPRESSION", JavaScriptLanguage.INSTANCE, VueJSVForExpressionImpl::new);

    IElementType FILTER_EXPRESSION =
        new ElementTypeAsPsiFactory("VUE_JS:FILTER_EXPRESSION", JavaScriptLanguage.INSTANCE, VueJSFilterExpressionImpl::new);

    IElementType FILTER_REFERENCE_EXPRESSION =
        new ElementTypeAsPsiFactory("VUE_JS:FILTER_REFERENCE_EXPRESSION", JavaScriptLanguage.INSTANCE, VueJSFilterReferenceExpressionImpl::new);

    IElementType FILTER_ARGUMENTS_LIST =
        new ElementTypeAsPsiFactory("VUE_JS:FILTER_ARGUMENTS_LIST", JavaScriptLanguage.INSTANCE, VueJSFilterExpressionImpl::new);

    IElementType SLOT_PROPS_EXPRESSION =
        new ElementTypeAsPsiFactory("VUE_JS:SLOT_PROPS_EXPRESSION", JavaScriptLanguage.INSTANCE, VueJSSlotPropsExpressionImpl::new);
}
