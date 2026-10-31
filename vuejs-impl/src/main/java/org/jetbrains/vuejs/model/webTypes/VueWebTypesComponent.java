package org.jetbrains.vuejs.model.webTypes;

import consulo.language.psi.PsiElement;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A component of web-types ({@code VBtn} of Vuetify, {@code Transition} of Vue): its props, events and slots by name.
 */
public class VueWebTypesComponent extends VueWebTypesSymbol {
    private final VueWebTypesEntry myEntry;

    public VueWebTypesComponent(String name, VueWebTypesEntry entry, PsiElement source) {
        super(name, entry.symbol(), source);
        myEntry = entry;
    }

    public Map<String, PsiElement> getProps() {
        return toElements(myEntry.props());
    }

    public Map<String, PsiElement> getEvents() {
        return toElements(myEntry.events());
    }

    public Map<String, PsiElement> getSlots() {
        return toElements(myEntry.slots());
    }

    public boolean isDeprecated() {
        return myEntry.symbol().deprecated();
    }

    public boolean isDeprecatedProp(String name) {
        return myEntry.props().stream().anyMatch(prop -> prop.deprecated() && prop.name().equals(name));
    }

    private Map<String, PsiElement> toElements(List<VueWebTypesInfo> infos) {
        Map<String, PsiElement> result = new LinkedHashMap<>();
        for (VueWebTypesInfo info : infos) {
            result.putIfAbsent(info.name(), new VueWebTypesSymbol(info, getParent()));
        }
        return result;
    }
}
