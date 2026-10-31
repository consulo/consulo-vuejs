package org.jetbrains.vuejs.codeInsight;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class VueModifierCompletionTest {
    private static List<String> variants(String typed) {
        return java.util.Objects.requireNonNull(VueModifierCompletionContributor.getModifierVariants(typed), typed);
    }

    @Test
    public void testModifiers() {
        assertTrue(variants("@click.pr").contains("prevent"));
        assertTrue(variants("@click.pr").contains("middle"));
        assertTrue(variants("v-on:keyup.").contains("enter"));
        assertEquals(List.of("lazy", "number", "trim"), VueModifierCompletionContributor.getModifierVariants("v-model."));
        assertEquals(List.of("number", "trim"), VueModifierCompletionContributor.getModifierVariants("v-model.lazy."));
        assertTrue(variants(":title.").contains("prop"));
        assertNull(VueModifierCompletionContributor.getModifierVariants("class"));
        assertNull(VueModifierCompletionContributor.getModifierVariants("data.x"));
    }
}
