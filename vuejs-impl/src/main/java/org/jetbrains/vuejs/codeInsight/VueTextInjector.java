package org.jetbrains.vuejs.codeInsight;

import consulo.annotation.component.ExtensionImpl;
import consulo.language.psi.PsiElement;
import consulo.xml.language.psi.XmlText;

@ExtensionImpl
public class VueTextInjector extends VueInjector {
    @Override
    public Class<? extends PsiElement> getElementClass() {
        return XmlText.class;
    }
}
