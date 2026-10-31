package org.jetbrains.vuejs.codeInsight.attributes;

import com.intellij.xml.impl.schema.AnyXmlAttributeDescriptor;
import consulo.language.psi.PsiElement;

/**
 * An attribute of a component tag setting a prop ({@code title}, {@code :title}) or listening to an event
 * ({@code @change}): navigates to the declaration of the prop / event.
 */
public class VueAttributeDescriptor extends AnyXmlAttributeDescriptor {
    private final PsiElement myDeclaration;

    public VueAttributeDescriptor(String attributeName, PsiElement declaration) {
        super(attributeName);
        myDeclaration = declaration;
    }

    @Override
    public PsiElement getDeclaration() {
        return myDeclaration;
    }
}
