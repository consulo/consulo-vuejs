package org.jetbrains.vuejs.model.webTypes;

import org.jspecify.annotations.Nullable;

/**
 * A symbol of a web-types file: a component, directive, prop, event or slot with its documentation.
 *
 * @param description the description (markdown, the {@code description-markup} of Vue's web-types)
 * @param docUrl      the {@code doc-url}
 * @param deprecated  {@code "deprecated": true} or a deprecation message
 */
public record VueWebTypesInfo(String name, @Nullable String description, @Nullable String docUrl, boolean deprecated) {
}
