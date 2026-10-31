package org.jetbrains.vuejs.codeInsight.tags;

import com.intellij.xml.XmlTagNameProvider;
import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.component.ExtensionImpl;
import consulo.language.editor.completion.lookup.LookupElement;
import consulo.language.editor.completion.lookup.LookupElementBuilder;
import consulo.vuejs.icon.VueIconGroup;
import consulo.xml.language.psi.XmlTag;
import org.jetbrains.vuejs.codeInsight.VueComponents;
import org.jetbrains.vuejs.codeInsight.VueUtil;
import org.jetbrains.vuejs.lang.html.VueFile;

import java.util.List;

/**
 * The components of the file in the tag name completion of a template ({@code <MyButton>}, also {@code <my-button>}).
 */
@ExtensionImpl
public class VueTagNameProvider implements XmlTagNameProvider {
    @Override
    @RequiredReadAction
    public void addTagNameVariants(List<LookupElement> elements, XmlTag tag, String prefix) {
        if (!(tag.getContainingFile() instanceof VueFile vueFile) || tag.getParentTag() == null) {
            return;
        }
        VueComponents.getComponents(vueFile).forEach((name, declaration) -> {
            elements.add(LookupElementBuilder.create(declaration, name).withIcon(VueIconGroup.vue()).withTypeText("component"));
            String kebabName = VueUtil.fromAsset(name);
            if (!kebabName.equals(name)) {
                elements.add(LookupElementBuilder.create(declaration, kebabName).withIcon(VueIconGroup.vue()).withTypeText("component"));
            }
        });
    }
}
