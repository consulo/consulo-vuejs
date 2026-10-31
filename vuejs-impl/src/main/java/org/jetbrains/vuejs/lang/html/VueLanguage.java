package org.jetbrains.vuejs.lang.html;

import consulo.html.language.HTMLLanguage;
import consulo.localize.LocalizeValue;

/**
 * Vue single-file components: an HTML dialect (JetBrains: {@code WebFrameworkHtmlDialect("Vue")}). HTML extensions
 * apply through the base language, and HTML checks ({@code instanceof HTMLLanguage}) see Vue as HTML.
 */
public final class VueLanguage extends HTMLLanguage {
    public static final VueLanguage INSTANCE = new VueLanguage();

    private VueLanguage() {
        super(HTMLLanguage.INSTANCE, "Vue", "text/x-vue");
    }

    @Override
    public LocalizeValue getDisplayName() {
        return LocalizeValue.of("Vue");
    }
}
