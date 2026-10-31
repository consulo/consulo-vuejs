// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.inspections;

import consulo.annotation.component.ExtensionImpl;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.xml.codeInspection.DefaultXmlSuppressionProvider;
import org.jetbrains.vuejs.lang.html.VueFile;

import java.util.Set;

/**
 * The id inspections of XML don't apply to templates: {@code id} values are often bound or repeated in
 * {@code v-if} / {@code v-else} branches (JetBrains: {@code VueXmlSuppressionProvider}). Other suppressions work as
 * in XML ({@code <!--suppress ...-->}).
 */
@ExtensionImpl
public class VueXmlSuppressionProvider extends DefaultXmlSuppressionProvider {
    private static final Set<String> SUPPRESSED_TOOL_IDS = Set.of("XmlInvalidId", "XmlDuplicatedId");

    @Override
    public boolean isProviderAvailable(PsiFile file) {
        return file instanceof VueFile;
    }

    @Override
    public boolean isSuppressedFor(PsiElement element, String inspectionId) {
        // the default provider answers for the comments; it runs too
        return SUPPRESSED_TOOL_IDS.contains(inspectionId) && element.getContainingFile() instanceof VueFile;
    }
}
