package org.jetbrains.vuejs.codeInsight;

import com.intellij.lang.javascript.psi.JSNamedElement;
import consulo.annotation.access.RequiredReadAction;
import consulo.language.impl.psi.FakePsiElement;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.util.IncorrectOperationException;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * A declaration without a named element of its own, like the props of {@code props: ['title']} (JetBrains:
 * {@code VueImplicitElement}): named after the string, navigating to the string literal.
 */
public class VueImplicitElement extends FakePsiElement implements JSNamedElement {
    private final String myName;
    private final PsiElement mySource;

    public VueImplicitElement(String name, PsiElement source) {
        myName = name;
        mySource = source;
    }

    @Override
    public String getName() {
        return myName;
    }

    @Override
    public PsiElement setName(String name) throws IncorrectOperationException {
        throw new IncorrectOperationException();
    }

    @Override
    public PsiElement getParent() {
        return mySource;
    }

    @Override
    public PsiElement getNavigationElement() {
        return mySource;
    }

    @Nullable
    @Override
    public PsiElement getNameIdentifier() {
        return mySource;
    }

    @Override
    @RequiredReadAction
    public PsiFile getContainingFile() {
        return Objects.requireNonNull(mySource.getContainingFile());
    }

    @Override
    public boolean isValid() {
        return mySource.isValid();
    }

    @Override
    @RequiredReadAction
    public int getTextOffset() {
        return mySource.getTextOffset();
    }

    @Override
    public boolean isEquivalentTo(@Nullable PsiElement another) {
        return this == another
            || another instanceof VueImplicitElement other && myName.equals(other.myName) && mySource.equals(other.mySource)
            || mySource.equals(another);
    }

    @Override
    public boolean equals(@Nullable Object o) {
        return o instanceof VueImplicitElement other && myName.equals(other.myName) && mySource.equals(other.mySource);
    }

    @Override
    public int hashCode() {
        return 31 * myName.hashCode() + mySource.hashCode();
    }

    @Override
    public String toString() {
        return "VueImplicitElement(" + myName + ")";
    }
}
