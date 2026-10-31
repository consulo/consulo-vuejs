package org.jetbrains.vuejs.lang.html.lexer;

import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * The languages of {@code <script lang="...">} and {@code <style lang="...">} of a single-file component, as mime types
 * (JetBrains: {@code VueScriptLangs}, {@code styleLanguage}).
 */
public final class VueLangs {
    private VueLangs() {
    }

    @Nullable
    public static String getMimeType(String lang, boolean style) {
        String value = lang.toLowerCase(Locale.ROOT);
        if (style) {
            return switch (value) {
                case "css" -> "text/css";
                case "scss" -> "text/x-scss";
                case "postcss", "pcss" -> "text/postcss";
                default -> null;
            };
        }
        return switch (value) {
            case "ts", "tsx", "typescript" -> "application/typescript";
            case "js", "jsx", "javascript" -> "text/javascript";
            default -> null;
        };
    }
}
