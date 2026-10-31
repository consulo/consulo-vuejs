// Copyright 2000-2022 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.codeInsight;

import consulo.util.lang.StringUtil;

/**
 * Port of the name conversions of JetBrains' {@code VueUtil.kt}.
 */
public final class VueUtil {
    private VueUtil() {
    }

    /**
     * Convert to hyphen-case.
     */
    public static String fromAsset(String name) {
        return fromAsset(name, false);
    }

    public static String fromAsset(String name, boolean hyphenBeforeDigit) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            if (Character.isUpperCase(ch)) {
                if (!result.isEmpty() && result.charAt(result.length() - 1) != '-') {
                    result.append('-');
                }
                result.append(StringUtil.toLowerCase(ch));
            }
            else if (ch >= '0' && ch <= '9') {
                if (hyphenBeforeDigit && !result.isEmpty()) {
                    char last = result.charAt(result.length() - 1);
                    if (last != '-' && !Character.isDigit(last)) {
                        result.append('-');
                    }
                }
                result.append(ch);
            }
            else {
                result.append(ch);
            }
        }
        return result.toString();
    }

    /**
     * Convert to camel-case.
     */
    public static String toAsset(String name) {
        return toAsset(name, false);
    }

    public static String toAsset(String name, boolean capitalized) {
        StringBuilder result = new StringBuilder();
        boolean nextCapitalized = capitalized;
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            if (ch == '-') {
                nextCapitalized = true;
            }
            else if (nextCapitalized) {
                result.append(StringUtil.toUpperCase(ch));
                nextCapitalized = false;
            }
            else {
                result.append(ch);
            }
        }
        return result.toString();
    }
}
