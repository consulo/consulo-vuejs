package org.jetbrains.vuejs.model.webTypes;

import org.jetbrains.vuejs.model.VueBuiltInContributor;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class VueBuiltInWebTypesTest {
    @Test
    public void testBundledComponents() {
        Map<String, VueWebTypesEntry> components = VueBuiltInContributor.getEntries().stream()
            .filter(entry -> !entry.directive())
            .collect(Collectors.toMap(entry -> entry.symbol().name(), entry -> entry));
        assertEquals(java.util.Set.of("Component", "Transition", "TransitionGroup", "KeepAlive", "Suspense", "Teleport"), components.keySet());
        // extends "Transition components base" (abstract, not a component itself)
        List<String> transitionProps = get(components, "Transition").props().stream().map(VueWebTypesInfo::name).toList();
        assertTrue(transitionProps.containsAll(List.of("mode", "name", "appear", "enterFromClass")), transitionProps.toString());
        assertTrue(get(components, "TransitionGroup").events().stream().anyMatch(event -> event.name().equals("after-enter")));
        assertEquals("https://v3.vuejs.org/api/built-in-components.html#keep-alive", get(components, "KeepAlive").symbol().docUrl());
    }

    private static VueWebTypesEntry get(Map<String, VueWebTypesEntry> components, String name) {
        return java.util.Objects.requireNonNull(components.get(name), name);
    }

    @Test
    public void testBundledDirectives() {
        List<String> directives = VueBuiltInContributor.getEntries().stream().filter(VueWebTypesEntry::directive).map(entry -> entry.symbol().name()).toList();
        assertTrue(directives.containsAll(List.of("if", "else-if", "for", "model", "memo", "once")), directives.toString());
        assertFalse(directives.stream().anyMatch(name -> name.contains(" ")), directives.toString());
    }

    @Test
    public void testRender() {
        String html = VueWebTypesDocumentationProvider.render("v-text",
            new VueWebTypesInfo("text", "Updates `textContent` <b>.\n\nSee [docs](https://vuejs.org).", "https://x/y", true));
        assertTrue(html.contains("<code>textContent</code>"), html);
        assertTrue(html.contains("&lt;b&gt;"), html);
        assertTrue(html.contains("<a href='https://vuejs.org'>docs</a>"), html);
        assertTrue(html.contains("<b>Deprecated</b>"), html);
        assertTrue(html.contains("<a href='https://x/y'>"), html);
    }
}
