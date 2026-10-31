package org.jetbrains.vuejs.codeInsight.attributes;

import com.intellij.xml.XmlAttributeDescriptorsProvider;
import com.intellij.xml.impl.schema.AnyXmlAttributeDescriptor;
import consulo.annotation.component.ExtensionImpl;
import consulo.xml.descriptor.XmlAttributeDescriptor;
import consulo.xml.language.psi.XmlTag;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The directives ({@code v-if}, {@code @click}, {@code :prop}, {@code #slot}) and the special attributes of Vue
 * ({@code key}, {@code ref}, {@code is}, {@code slot-scope}, {@code scoped} of {@code <style>}, ...) on HTML tags of a
 * single-file component, so they aren't unknown HTML attributes; the built-in directives are offered by completion.
 */
@ExtensionImpl
public class VueAttributeDescriptorsProvider implements XmlAttributeDescriptorsProvider {
    @Override
    public XmlAttributeDescriptor[] getAttributeDescriptors(XmlTag context) {
        if (!(context.getContainingFile() instanceof VueFile)) {
            return XmlAttributeDescriptor.EMPTY;
        }
        List<XmlAttributeDescriptor> result = new ArrayList<>();
        for (VueAttributeNameParser.VueDirectiveKind kind : VueAttributeNameParser.VueDirectiveKind.values()) {
            String name = kind.getDirectiveName();
            if (name != null) {
                result.add(new AnyXmlAttributeDescriptor(VueAttributeNameParser.ATTR_DIRECTIVE_PREFIX + name));
            }
        }
        return result.toArray(XmlAttributeDescriptor.EMPTY);
    }

    @Nullable
    @Override
    public XmlAttributeDescriptor getAttributeDescriptor(String attributeName, XmlTag context) {
        if (!(context.getContainingFile() instanceof VueFile)) {
            return null;
        }
        VueAttributeNameParser.VueAttributeInfo info = VueAttributeNameParser.parse(attributeName, context);
        return info.getKind() != VueAttributeNameParser.VueAttributeKind.PLAIN ? new AnyXmlAttributeDescriptor(attributeName) : null;
    }
}
