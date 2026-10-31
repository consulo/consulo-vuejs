package org.jetbrains.vuejs.model.webTypes;

import org.jetbrains.vuejs.util.JsonLite;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A component ({@code directive == false}) or directive (named without {@code v-}) of a web-types file.
 */
public record VueWebTypesEntry(VueWebTypesInfo symbol, boolean directive, List<VueWebTypesInfo> props, List<VueWebTypesInfo> events,
                               List<VueWebTypesInfo> slots) {
    private static final String COMPONENTS_PATH = "/html/vue-components/";

    /**
     * The entries of a web-types file: {@code contributions.html.vue-components} / {@code vue-directives}, or the older
     * {@code tags} / the {@code attributes} named {@code v-*}; {@code abstract} components are left out, {@code extends}
     * of another component of the file adds its props / events / slots.
     */
    public static List<VueWebTypesEntry> parse(String text) {
        List<VueWebTypesEntry> result = new ArrayList<>();
        if (!(JsonLite.parse(text) instanceof Map<?, ?> webTypes) || !(webTypes.get("contributions") instanceof Map<?, ?> contributions)
            || !(contributions.get("html") instanceof Map<?, ?> html)) {
            return result;
        }
        Object components = html.containsKey("vue-components") ? html.get("vue-components") : html.get("tags");
        if (components instanceof List<?> list) {
            Map<String, Map<?, ?>> byName = new LinkedHashMap<>();
            for (Object component : list) {
                if (component instanceof Map<?, ?> map && map.get("name") instanceof String name) {
                    byName.put(name, map);
                }
            }
            for (Map<?, ?> map : byName.values()) {
                if (Boolean.TRUE.equals(map.get("abstract"))) {
                    continue;
                }
                List<VueWebTypesInfo> props = new ArrayList<>();
                List<VueWebTypesInfo> events = new ArrayList<>();
                List<VueWebTypesInfo> slots = new ArrayList<>();
                Map<?, ?> current = map;
                for (int depth = 0; current != null && depth < 5; depth++) {
                    Object eventList = current.get("js") instanceof Map<?, ?> js ? js.get("events") : current.get("events");
                    props.addAll(infos(current.containsKey("props") ? current.get("props") : current.get("attributes")));
                    events.addAll(infos(eventList));
                    slots.addAll(infos(current.get("slots")));
                    current = current.get("extends") instanceof String base && base.startsWith(COMPONENTS_PATH)
                        ? byName.get(base.substring(COMPONENTS_PATH.length()))
                        : null;
                }
                result.add(new VueWebTypesEntry(info(map), false, props, events, slots));
            }
        }
        boolean newFormat = html.containsKey("vue-directives");
        if ((newFormat ? html.get("vue-directives") : html.get("attributes")) instanceof List<?> list) {
            for (Object directive : list) {
                if (directive instanceof Map<?, ?> map && map.get("name") instanceof String name && (newFormat || name.startsWith("v-"))
                    && name.indexOf(' ') < 0) {
                    VueWebTypesInfo info = info(map);
                    String directiveName = name.startsWith("v-") ? name.substring(2) : name;
                    result.add(new VueWebTypesEntry(new VueWebTypesInfo(directiveName, info.description(), info.docUrl(), info.deprecated()),
                        true, List.of(), List.of(), List.of()));
                }
            }
        }
        return result;
    }

    private static List<VueWebTypesInfo> infos(@Nullable Object list) {
        List<VueWebTypesInfo> result = new ArrayList<>();
        if (list instanceof List<?> items) {
            for (Object item : items) {
                if (item instanceof Map<?, ?> map && map.get("name") instanceof String) {
                    result.add(info(map));
                }
            }
        }
        return result;
    }

    private static VueWebTypesInfo info(Map<?, ?> symbol) {
        Object deprecated = symbol.get("deprecated");
        return new VueWebTypesInfo(String.valueOf(symbol.get("name")),
            symbol.get("description") instanceof String description ? description : null,
            symbol.get("doc-url") instanceof String docUrl ? docUrl : null,
            Boolean.TRUE.equals(deprecated) || deprecated instanceof String);
    }
}
