package org.jetbrains.vuejs.model.webTypes;

import consulo.language.psi.PsiElement;
import org.jetbrains.vuejs.codeInsight.VueImplicitElement;

/**
 * A symbol of a web-types file as a declaration, with its documentation ({@link VueWebTypesDocumentationProvider}).
 */
public class VueWebTypesSymbol extends VueImplicitElement {
    private final VueWebTypesInfo myInfo;

    public VueWebTypesSymbol(VueWebTypesInfo info, PsiElement source) {
        this(info.name(), info, source);
    }

    /**
     * @param name the name used (the kebab-case name of a component)
     */
    public VueWebTypesSymbol(String name, VueWebTypesInfo info, PsiElement source) {
        super(name, source);
        myInfo = info;
    }

    public VueWebTypesInfo getInfo() {
        return myInfo;
    }
}
