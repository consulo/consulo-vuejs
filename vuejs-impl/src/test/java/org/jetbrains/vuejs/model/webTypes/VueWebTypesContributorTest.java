package org.jetbrains.vuejs.model.webTypes;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class VueWebTypesContributorTest {
    @Test
    public void testNewFormat() {
        assertEquals(Map.of("MyButton", List.of("color", "size"), "v-ripple", List.of()), VueWebTypesContributor.parseComponentProps("""
            {
              "$schema": "http://json.schemastore.org/web-types",
              "framework": "vue",
              "name": "my-ui",
              "version": "1.0.0",
              "contributions": {
                "html": {
                  "vue-components": [
                    {"name": "MyButton", "props": [{"name": "color", "type": "string"}, {"name": "size", "default": "\\"md\\""}],
                     "js": {"events": [{"name": "click"}]}, "slots": [{"name": "default"}]}
                  ],
                  "vue-directives": [{"name": "ripple"}]
                }
              }
            }
            """));
    }

    @Test
    public void testTagsFormat() {
        assertEquals(Map.of("v-btn", List.of("block"), "v-ripple", List.of()), VueWebTypesContributor.parseComponentProps("""
            {"framework": "vue", "name": "vuetify", "contributions": {"html": {
              "tags": [{"name": "v-btn", "attributes": [{"name": "block", "value": {"kind": "expression", "type": "boolean"}}],
                        "events": [{"name": "click"}], "slots": [{"name": "default"}]}],
              "attributes": [{"name": "v-ripple"}, {"name": "dark"}]
            }}}
            """));
    }
}
