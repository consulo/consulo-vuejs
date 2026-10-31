package org.jetbrains.vuejs.codeInsight;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The names of Nuxt's auto-imported components.
 */
public class VueGlobalComponentsTest {
    @Test
    public void testNuxtComponentNames() {
        assertEquals("Button", VueGlobalComponents.getNuxtComponentName(List.of(), "Button"));
        assertEquals("MyButton", VueGlobalComponents.getNuxtComponentName(List.of(), "my-button"));
        assertEquals("BaseButton", VueGlobalComponents.getNuxtComponentName(List.of("Base"), "Button"));
        assertEquals("BaseButton", VueGlobalComponents.getNuxtComponentName(List.of("Base"), "BaseButton"));
        assertEquals("BaseFooButton", VueGlobalComponents.getNuxtComponentName(List.of("Base", "Foo"), "Button"));
        assertEquals("BaseFooButton", VueGlobalComponents.getNuxtComponentName(List.of("Base", "Foo"), "FooButton"));
        assertEquals("Card", VueGlobalComponents.getNuxtComponentName(List.of("Card"), "index"));
    }
}
