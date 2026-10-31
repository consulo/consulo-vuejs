package org.jetbrains.vuejs.codeInsight.attributes;

import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser.VueDirectiveKind;

import java.util.List;

/**
 * The modifiers of the built-in directives (JetBrains lists them in the web-types of Vue: {@code v-on},
 * {@code v-model}, {@code v-bind}).
 */
public final class VueModifiers {
    public static final List<String> EVENT_MODIFIERS = List.of("stop", "prevent", "capture", "self", "once", "passive", "native");
    public static final List<String> KEY_MODIFIERS =
        List.of("enter", "tab", "delete", "esc", "space", "up", "down", "left", "right", "ctrl", "alt", "shift", "meta", "exact", "middle");
    public static final List<String> MODEL_MODIFIERS = List.of("lazy", "number", "trim");
    public static final List<String> BIND_MODIFIERS = List.of("prop", "camel", "attr", "sync");

    private VueModifiers() {
    }

    /**
     * The modifiers of a directive, for the event {@code eventName} for {@code v-on} (key modifiers for the key
     * events).
     */
    public static List<String> getModifiers(VueDirectiveKind kind, String eventName) {
        return switch (kind) {
            case ON -> {
                if (eventName.startsWith("key")) {
                    List<String> result = new java.util.ArrayList<>(EVENT_MODIFIERS);
                    result.addAll(KEY_MODIFIERS);
                    yield result;
                }
                if (eventName.startsWith("click") || eventName.startsWith("mouse") || eventName.equals("contextmenu")) {
                    List<String> result = new java.util.ArrayList<>(EVENT_MODIFIERS);
                    result.addAll(List.of("left", "right", "middle", "ctrl", "alt", "shift", "meta", "exact"));
                    yield result;
                }
                yield EVENT_MODIFIERS;
            }
            case MODEL -> MODEL_MODIFIERS;
            case BIND -> BIND_MODIFIERS;
            default -> List.of();
        };
    }
}
