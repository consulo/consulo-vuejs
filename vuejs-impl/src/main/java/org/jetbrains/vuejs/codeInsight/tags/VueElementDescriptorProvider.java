package org.jetbrains.vuejs.codeInsight.tags;

import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.language.psi.PsiElement;
import consulo.xml.descriptor.XmlElementDescriptor;
import consulo.xml.language.psi.XmlTag;
import consulo.xml.psi.impl.source.xml.XmlElementDescriptorProvider;
import org.jetbrains.vuejs.codeInsight.VueComponents;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jspecify.annotations.Nullable;

/**
 * Tags of a template using a component of the file (JetBrains: the component symbols of {@code VueWebSymbolsScope}).
 */
@ExtensionImpl
public class VueElementDescriptorProvider implements XmlElementDescriptorProvider {
    @Nullable
    @Override
    @RequiredReadAction
    public XmlElementDescriptor getDescriptor(XmlTag tag) {
        if (!(tag.getContainingFile() instanceof VueFile vueFile) || !isInTemplate(tag)) {
            return null;
        }
        String name = tag.getName();
        PsiElement component = VueComponents.findComponent(vueFile, name);
        return component != null ? new VueElementDescriptor(name, component, tag.getNSDescriptor(tag.getNamespace(), true)) : null;
    }

    private static boolean isInTemplate(XmlTag tag) {
        XmlTag parent = tag.getParentTag();
        if (parent == null) {
            return false;
        }
        while (parent.getParentTag() != null) {
            parent = parent.getParentTag();
        }
        return "template".equals(parent.getName());
    }
}
