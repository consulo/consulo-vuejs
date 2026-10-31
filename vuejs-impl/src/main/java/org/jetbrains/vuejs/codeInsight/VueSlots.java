package org.jetbrains.vuejs.codeInsight;

import java.util.Collections;
import consulo.util.dataholder.Key;
import consulo.language.psi.util.LanguageCachedValueUtil;
import consulo.application.util.CachedValueProvider;
import consulo.application.util.CachedValue;
import consulo.annotation.access.RequiredReadAction;
import consulo.language.psi.PsiElement;
import consulo.language.psi.util.PsiTreeUtil;
import consulo.xml.language.psi.XmlDocument;
import consulo.xml.language.psi.XmlTag;
import org.jetbrains.vuejs.codeInsight.tags.VueElementDescriptor;
import org.jetbrains.vuejs.lang.html.VueFile;
import org.jetbrains.vuejs.model.webTypes.VueWebTypesComponent;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The slots of the component a slot is given to: {@code <template #header>} of a component tag (or {@code v-slot} on
 * the component tag itself) and the {@code <slot name="header">} of the component's template.
 */
public final class VueSlots {
    public static final String DEFAULT_SLOT = "default";
    private static final String SLOT_TAG = "slot";
    private static final String NAME_ATTRIBUTE = "name";

    private VueSlots() {
    }

    /**
     * The slots of the component, by their names ({@code default} for the slot without a name), {@code null} when the
     * component isn't known (not a single-file component of the project).
     */
    @Nullable
    @RequiredReadAction
    public static Map<String, PsiElement> getSlotsOrNull(XmlTag slotUser) {
        XmlTag componentTag = "template".equals(slotUser.getName()) ? slotUser.getParentTag() : slotUser;
        if (componentTag == null || !(componentTag.getDescriptor() instanceof VueElementDescriptor descriptor)) {
            return null;
        }
        PsiElement declaration = descriptor.getDeclaration();
        if (declaration instanceof VueWebTypesComponent component) {
            return component.getSlots();
        }
        VueFile componentFile = declaration != null ? VueComponents.findComponentFile(declaration) : null;
        return componentFile != null && componentFile.getDocument() != null ? getFileSlots(componentFile) : null;
    }

    private static final Key<CachedValue<Map<String, PsiElement>>> SLOTS_KEY = Key.create("VueSlots.SLOTS");

    /**
     * The {@code <slot>}s of the template of a single-file component; cached until the file changes.
     */
    @RequiredReadAction
    public static Map<String, PsiElement> getFileSlots(VueFile componentFile) {
        return LanguageCachedValueUtil.getCachedValue(componentFile, SLOTS_KEY,
            () -> CachedValueProvider.Result.create(computeFileSlots(componentFile), componentFile));
    }

    @RequiredReadAction
    private static Map<String, PsiElement> computeFileSlots(VueFile componentFile) {
        Map<String, PsiElement> result = new LinkedHashMap<>();
        XmlDocument document = componentFile.getDocument();
        if (document == null) {
            return result;
        }
        for (XmlTag template : PsiTreeUtil.getChildrenOfTypeAsList(document, XmlTag.class)) {
            if (!"template".equals(template.getName())) {
                continue;
            }
            for (XmlTag slot : PsiTreeUtil.findChildrenOfType(template, XmlTag.class)) {
                if (SLOT_TAG.equals(slot.getName())) {
                    String name = slot.getAttributeValue(NAME_ATTRIBUTE);
                    result.putIfAbsent(name == null || name.isEmpty() ? DEFAULT_SLOT : name, slot);
                }
            }
        }
        return Collections.unmodifiableMap(result);
    }

    @RequiredReadAction
    public static Map<String, PsiElement> getSlots(XmlTag slotUser) {
        Map<String, PsiElement> slots = getSlotsOrNull(slotUser);
        return slots != null ? slots : Map.of();
    }

    @Nullable
    @RequiredReadAction
    public static PsiElement findSlot(XmlTag slotUser, String name) {
        return getSlots(slotUser).get(name);
    }
}
