package org.jetbrains.vuejs.codeInsight;

import consulo.annotation.component.ExtensionImpl;
import consulo.language.psi.PsiElement;
import consulo.xml.language.psi.XmlAttributeValue;

@ExtensionImpl
public class VueAttributeValueInjector extends VueInjector {
    @Override
    public Class<? extends PsiElement> getElementClass() {
        return XmlAttributeValue.class;
    }
}
