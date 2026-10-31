package org.jetbrains.vuejs.codeInsight.tags;

import com.intellij.xml.impl.schema.AnyXmlAttributeDescriptor;
import com.intellij.xml.impl.schema.AnyXmlElementDescriptor;
import consulo.annotation.access.RequiredReadAction;
import consulo.language.psi.PsiElement;
import consulo.xml.descriptor.XmlAttributeDescriptor;
import consulo.xml.descriptor.XmlNSDescriptor;
import consulo.xml.language.psi.XmlTag;
import org.jetbrains.vuejs.codeInsight.VueComponentEmits;
import org.jetbrains.vuejs.codeInsight.VueComponentProps;
import org.jetbrains.vuejs.codeInsight.VueComponents;
import org.jetbrains.vuejs.codeInsight.VueUtil;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeDescriptor;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jetbrains.vuejs.model.webTypes.VueWebTypesComponent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The descriptor of a tag using a component: navigates to the component, knows its props as attributes ({@code title},
 * {@code :title}, {@code v-bind:title}; kebab-case or camelCase) and events ({@code @change}), accepts any other attribute (fallthrough attributes,
 * events, directives) and leaves the descriptors of the children to the HTML namespace.
 */
public class VueElementDescriptor extends AnyXmlElementDescriptor {
    private final String myName;
    private final PsiElement myDeclaration;

    public VueElementDescriptor(String name, PsiElement declaration, @Nullable XmlNSDescriptor nsDescriptor) {
        super(null, nsDescriptor);
        myName = name;
        myDeclaration = declaration;
    }

    @Override
    public PsiElement getDeclaration() {
        return myDeclaration;
    }

    @Override
    public String getName(PsiElement context) {
        return myName;
    }

    @Override
    public String getName() {
        return myName;
    }

    @Override
    public String getQualifiedName() {
        return myName;
    }

    @Override
    public String getDefaultName() {
        return myName;
    }

    /**
     * The props of the component, by their names.
     */
    @RequiredReadAction
    public Map<String, PsiElement> getProps() {
        if (myDeclaration instanceof VueWebTypesComponent component) {
            return component.getProps();
        }
        VueFile componentFile = VueComponents.findComponentFile(myDeclaration);
        return componentFile != null ? VueComponentProps.getProps(componentFile) : Map.of();
    }

    /**
     * The events of the component, by their names.
     */
    @RequiredReadAction
    public Map<String, PsiElement> getEmits() {
        if (myDeclaration instanceof VueWebTypesComponent component) {
            return component.getEvents();
        }
        VueFile componentFile = VueComponents.findComponentFile(myDeclaration);
        return componentFile != null ? VueComponentEmits.getEmits(componentFile) : Map.of();
    }

    @Override
    @RequiredReadAction
    public XmlAttributeDescriptor[] getAttributesDescriptors(@Nullable XmlTag context) {
        List<XmlAttributeDescriptor> result = new ArrayList<>();
        getProps().forEach((name, declaration) -> result.add(new VueAttributeDescriptor(VueUtil.fromAsset(name), declaration)));
        getEmits().forEach((name, declaration) -> result.add(new VueAttributeDescriptor(VueAttributeNameParser.ATTR_EVENT_SHORTHAND + name, declaration)));
        return result.toArray(XmlAttributeDescriptor.EMPTY);
    }

    @Override
    @RequiredReadAction
    public XmlAttributeDescriptor getAttributeDescriptor(String attributeName, @Nullable XmlTag context) {
        String eventName = getEventName(attributeName);
        if (eventName != null) {
            for (Map.Entry<String, PsiElement> emit : getEmits().entrySet()) {
                if (emit.getKey().equals(eventName) || VueUtil.fromAsset(emit.getKey()).equals(eventName)
                    || emit.getKey().equals(VueUtil.toAsset(eventName))) {
                    return new VueAttributeDescriptor(attributeName, emit.getValue());
                }
            }
            return new AnyXmlAttributeDescriptor(attributeName);
        }
        String modelProp = getModelPropName(attributeName);
        if (modelProp != null) {
            Map<String, PsiElement> props = getProps();
            // v-model: modelValue (Vue 3) / value (Vue 2); v-model:title: title
            PsiElement prop = props.get(modelProp);
            if (prop == null && modelProp.equals(MODEL_VALUE)) {
                prop = props.get("value");
            }
            return prop != null ? new VueAttributeDescriptor(attributeName, prop) : new AnyXmlAttributeDescriptor(attributeName);
        }
        String propName = getPropName(attributeName);
        if (propName != null) {
            for (Map.Entry<String, PsiElement> prop : getProps().entrySet()) {
                if (prop.getKey().equals(propName) || prop.getKey().equals(VueUtil.toAsset(propName))) {
                    return new VueAttributeDescriptor(attributeName, prop.getValue());
                }
            }
        }
        return new AnyXmlAttributeDescriptor(attributeName);
    }

    private static final String MODEL_VALUE = "modelValue";

    /**
     * The prop of {@code v-model} ({@code modelValue}) / {@code v-model:title} ({@code title}).
     */
    @Nullable
    private static String getModelPropName(String attributeName) {
        if (!(VueAttributeNameParser.parse(attributeName) instanceof VueAttributeNameParser.VueDirectiveInfo directive)
            || directive.getDirectiveKind() != VueAttributeNameParser.VueDirectiveKind.MODEL) {
            return null;
        }
        String arguments = directive.getArguments();
        return arguments == null || arguments.isEmpty() ? MODEL_VALUE : VueUtil.toAsset(arguments);
    }

    /**
     * The event of an attribute: {@code @change}, {@code v-on:change.once}.
     */
    @Nullable
    private static String getEventName(String attributeName) {
        return VueAttributeNameParser.parse(attributeName) instanceof VueAttributeNameParser.VueDirectiveInfo directive
            && directive.getDirectiveKind() == VueAttributeNameParser.VueDirectiveKind.ON ? directive.getArguments() : null;
    }

    /**
     * The prop set by an attribute: {@code title}, {@code :title}, {@code v-bind:title.prop}.
     */
    @Nullable
    private static String getPropName(String attributeName) {
        VueAttributeNameParser.VueAttributeInfo info = VueAttributeNameParser.parse(attributeName);
        if (info instanceof VueAttributeNameParser.VueDirectiveInfo directive) {
            return directive.getDirectiveKind() == VueAttributeNameParser.VueDirectiveKind.BIND ? directive.getArguments() : null;
        }
        return info.getKind() == VueAttributeNameParser.VueAttributeKind.PLAIN ? info.getName() : null;
    }
}
