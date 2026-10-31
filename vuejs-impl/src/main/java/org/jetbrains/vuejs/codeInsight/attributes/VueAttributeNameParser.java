// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package org.jetbrains.vuejs.codeInsight.attributes;

import consulo.xml.language.psi.XmlTag;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Port of JetBrains' {@code VueAttributeNameParser}: the kind, argument and modifiers of an attribute of a template
 * ({@code v-on:click.prevent}, {@code @click}, {@code :prop}, {@code #slot}, {@code slot-scope}, ...).
 */
public final class VueAttributeNameParser {
    public static final String ATTR_DIRECTIVE_PREFIX = "v-";
    public static final char ATTR_EVENT_SHORTHAND = '@';
    public static final char ATTR_SLOT_SHORTHAND = '#';
    public static final char ATTR_ARGUMENT_PREFIX = ':';
    public static final char ATTR_MODIFIER_PREFIX = '.';

    private static final Map<String, VueDirectiveKind> DIRECTIVE_KIND_MAP = Stream.of(VueDirectiveKind.values())
        .filter(kind -> kind.getDirectiveName() != null)
        .collect(Collectors.toMap(kind -> Objects.requireNonNull(kind.getDirectiveName()), kind -> kind));

    private static final Map<String, List<VueAttributeKind>> ATTRIBUTE_KIND_MAP = Stream.of(VueAttributeKind.values())
        .filter(kind -> kind.getAttributeName() != null)
        .collect(Collectors.groupingBy(kind -> Objects.requireNonNull(kind.getAttributeName())));

    private VueAttributeNameParser() {
    }

    public static VueAttributeInfo parse(CharSequence attributeName) {
        return parse(attributeName, null, false);
    }

    public static VueAttributeInfo parse(CharSequence attributeName, @Nullable String context, boolean isTopLevel) {
        return parse(attributeName, kind -> kind.isValidIn(context, isTopLevel));
    }

    public static VueAttributeInfo parse(CharSequence attributeName, XmlTag context) {
        return parse(attributeName, kind -> kind.isValidIn(context));
    }

    private static VueAttributeInfo parse(CharSequence attributeNameSequence, Predicate<VueAttributeKind> isValid) {
        String attributeName = attributeNameSequence.toString();
        if (attributeName.isEmpty()) {
            return new VueAttributeInfo("", VueAttributeKind.PLAIN, Set.of());
        }

        String name;
        VueDirectiveKind kind;
        int paramsPos;
        boolean isShorthand = false;
        if (attributeName.charAt(0) == ATTR_EVENT_SHORTHAND) {
            name = "on";
            kind = VueDirectiveKind.ON;
            paramsPos = 0;
            isShorthand = true;
        }
        else if (attributeName.charAt(0) == ATTR_ARGUMENT_PREFIX) {
            name = "bind";
            kind = VueDirectiveKind.BIND;
            paramsPos = 0;
            isShorthand = true;
        }
        else if (attributeName.charAt(0) == ATTR_SLOT_SHORTHAND) {
            name = "slot";
            kind = VueDirectiveKind.SLOT;
            paramsPos = 0;
            isShorthand = true;
        }
        else if (attributeName.startsWith(ATTR_DIRECTIVE_PREFIX) && attributeName.length() > 2) {
            int nameEnd = indexOfFirst(attributeName, 0, ATTR_MODIFIER_PREFIX, ATTR_ARGUMENT_PREFIX);
            if (nameEnd < 0) {
                nameEnd = attributeName.length();
            }
            name = attributeName.substring(2, nameEnd);
            kind = DIRECTIVE_KIND_MAP.getOrDefault(name, VueDirectiveKind.CUSTOM);
            paramsPos = nameEnd;
        }
        else {
            int nameEnd = attributeName.indexOf(ATTR_MODIFIER_PREFIX);
            if (nameEnd < 0) {
                nameEnd = attributeName.length();
            }
            name = attributeName.substring(0, nameEnd);
            VueAttributeKind attributeKind = ATTRIBUTE_KIND_MAP.getOrDefault(name, List.of()).stream()
                .filter(isValid)
                .findFirst()
                .orElse(VueAttributeKind.PLAIN);
            return new VueAttributeInfo(name, attributeKind, parseModifiers(attributeName, nameEnd));
        }
        if (paramsPos >= attributeName.length()
            || (attributeName.charAt(paramsPos) != ATTR_EVENT_SHORTHAND
            && attributeName.charAt(paramsPos) != ATTR_ARGUMENT_PREFIX
            && attributeName.charAt(paramsPos) != ATTR_SLOT_SHORTHAND
            && attributeName.charAt(paramsPos) != ATTR_MODIFIER_PREFIX)) {
            return new VueDirectiveInfo(name, kind, null, isShorthand, Set.of());
        }

        String arguments;
        if (attributeName.charAt(paramsPos) == ATTR_MODIFIER_PREFIX) {
            return new VueDirectiveInfo(name, kind, null, isShorthand, parseModifiers(attributeName, paramsPos));
        }
        else {
            paramsPos++;
        }
        int lastBracket = attributeName.lastIndexOf(']');
        if (lastBracket >= paramsPos && attributeName.charAt(paramsPos) == '[') {
            arguments = attributeName.substring(paramsPos, lastBracket + 1);
            paramsPos = lastBracket + 1;
        }
        else {
            int firstDot = attributeName.indexOf(ATTR_MODIFIER_PREFIX, paramsPos);
            if (firstDot > 0) {
                arguments = attributeName.substring(paramsPos, firstDot);
                paramsPos = firstDot;
            }
            else {
                arguments = attributeName.substring(paramsPos);
                paramsPos = attributeName.length();
            }
        }
        return new VueDirectiveInfo(name, kind, arguments, isShorthand, parseModifiers(attributeName, paramsPos));
    }

    private static int indexOfFirst(String text, int from, char... chars) {
        for (int i = from; i < text.length(); i++) {
            for (char c : chars) {
                if (text.charAt(i) == c) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static Set<String> parseModifiers(String modifiers, int startPos) {
        if (startPos >= modifiers.length() || modifiers.charAt(startPos) != ATTR_MODIFIER_PREFIX) {
            return Set.of();
        }
        Set<String> result = new LinkedHashSet<>();
        int currentIndex = startPos;
        int prevDot = startPos;
        while (++currentIndex < modifiers.length()) {
            if (modifiers.charAt(currentIndex) == ATTR_MODIFIER_PREFIX) {
                if (prevDot < currentIndex) {
                    result.add(modifiers.substring(prevDot + 1, currentIndex));
                }
                prevDot = currentIndex;
            }
        }
        if (prevDot < modifiers.length()) {
            result.add(modifiers.substring(prevDot + 1));
        }
        return Collections.unmodifiableSet(result);
    }

    public static class VueAttributeInfo {
        private final String myName;
        private final VueAttributeKind myKind;
        private final Set<String> myModifiers;

        VueAttributeInfo(String name, VueAttributeKind kind, Set<String> modifiers) {
            myName = name;
            myKind = kind;
            myModifiers = modifiers;
        }

        public String getName() {
            return myName;
        }

        public VueAttributeKind getKind() {
            return myKind;
        }

        public Set<String> getModifiers() {
            return myModifiers;
        }

        public boolean requiresValue() {
            return myKind.requiresValue() && myModifiers.isEmpty();
        }

        public boolean injectJS() {
            return myKind.injectJS();
        }

        @Override
        public boolean equals(@Nullable Object o) {
            if (this == o) {
                return true;
            }
            if (o == null || getClass() != o.getClass()) {
                return false;
            }
            VueAttributeInfo that = (VueAttributeInfo) o;
            return myName.equals(that.myName) && myKind == that.myKind && myModifiers.equals(that.myModifiers);
        }

        @Override
        public int hashCode() {
            return Objects.hash(myName, myKind, myModifiers);
        }

        @Override
        public String toString() {
            return myName + " [" + myKind + ", modifiers=" + myModifiers + "]";
        }
    }

    public static final class VueDirectiveInfo extends VueAttributeInfo {
        private final VueDirectiveKind myDirectiveKind;
        @Nullable
        private final String myArguments;
        private final boolean myShorthand;

        VueDirectiveInfo(String name, VueDirectiveKind directiveKind, @Nullable String arguments, boolean isShorthand, Set<String> modifiers) {
            super(name, VueAttributeKind.DIRECTIVE, modifiers);
            myDirectiveKind = directiveKind;
            myArguments = arguments;
            myShorthand = isShorthand;
        }

        public VueDirectiveKind getDirectiveKind() {
            return myDirectiveKind;
        }

        @Nullable
        public String getArguments() {
            return myArguments;
        }

        public boolean isShorthand() {
            return myShorthand;
        }

        @Override
        public boolean requiresValue() {
            return myDirectiveKind.requiresValue() && getModifiers().isEmpty();
        }

        @Override
        public boolean injectJS() {
            return myDirectiveKind.injectJS();
        }

        @Override
        public boolean equals(@Nullable Object o) {
            return super.equals(o)
                && o instanceof VueDirectiveInfo that
                && myDirectiveKind == that.myDirectiveKind
                && Objects.equals(myArguments, that.myArguments);
        }

        @Override
        public int hashCode() {
            return 31 * (31 * super.hashCode() + myDirectiveKind.hashCode()) + Objects.hashCode(myArguments);
        }

        @Override
        public String toString() {
            return getName() + " [" + getKind() + ", args=" + myArguments + ", isShorthand=" + myShorthand + ", modifiers=" + getModifiers() + "]";
        }
    }

    public enum VueAttributeKind {
        PLAIN(null),
        DIRECTIVE(null),
        SLOT("slot", false, true, true, null, true),
        REF("ref"),
        IS("is"),
        KEY("key"),
        SCOPE("scope", true, true, true, "template", false),
        SLOT_SCOPE("slot-scope", true, true, true, null, true),
        SLOT_NAME("name", false, true, false, "slot", false),
        STYLE_SCOPED("scoped", false, false, false, "style", true),
        STYLE_MODULE("module", false, false, false, "style", true),
        STYLE_SRC("src", false, true, false, "style", true),
        STYLE_LANG("lang", false, true, false, "style", true),
        TEMPLATE_FUNCTIONAL("functional", false, false, false, "template", true),
        TEMPLATE_SRC("src", false, true, false, "template", true),
        TEMPLATE_LANG("lang", false, true, false, "template", true),
        SCRIPT_ID("id", false, true, false, "script", false),
        SCRIPT_SRC("src", false, true, false, "script", true),
        SCRIPT_LANG("lang", false, true, false, "script", true),
        SCRIPT_SETUP("setup", false, false, false, "script", true),
        SCRIPT_VAPOR("vapor", false, false, false, "script", true),
        SCRIPT_GENERIC("generic", true, true, false, "script", false);

        @Nullable
        private final String myAttributeName;
        private final boolean myInjectJS;
        private final boolean myRequiresValue;
        private final boolean myDeprecated;
        @Nullable
        private final String myRequiresTag;
        private final boolean myOnlyTopLevelTag;

        VueAttributeKind(@Nullable String attributeName) {
            this(attributeName, false, true, false, null, true);
        }

        VueAttributeKind(@Nullable String attributeName, boolean injectJS, boolean requiresValue, boolean deprecated,
                         @Nullable String requiresTag, boolean onlyTopLevelTag) {
            myAttributeName = attributeName;
            myInjectJS = injectJS;
            myRequiresValue = requiresValue;
            myDeprecated = deprecated;
            myRequiresTag = requiresTag;
            myOnlyTopLevelTag = onlyTopLevelTag;
        }

        @Nullable
        public String getAttributeName() {
            return myAttributeName;
        }

        public boolean injectJS() {
            return myInjectJS;
        }

        public boolean requiresValue() {
            return myRequiresValue;
        }

        public boolean isDeprecated() {
            return myDeprecated;
        }

        @Nullable
        public String getRequiresTag() {
            return myRequiresTag;
        }

        public boolean isValidIn(@Nullable String context, boolean isTopLevel) {
            return myRequiresTag == null
                || ((!myOnlyTopLevelTag || isTopLevel) && context != null && context.toLowerCase(Locale.US).equals(myRequiresTag));
        }

        public boolean isValidIn(XmlTag context) {
            return isValidIn(context.getName(), context.getParentTag() == null);
        }
    }

    public enum VueDirectiveKind {
        CUSTOM(false, true, false),
        BIND,
        ON,
        CLOAK(true, false, false),
        ELSE(true, false, false),
        ELSE_IF,
        FOR,
        HTML,
        IF,
        MODEL,
        ONCE(true, false, false),
        PRE(true, false, false),
        SHOW,
        SLOT(true, true, false),
        TEXT;

        private final boolean myHasName;
        private final boolean myInjectJS;
        private final boolean myRequiresValue;

        VueDirectiveKind() {
            this(true, true, true);
        }

        VueDirectiveKind(boolean hasName, boolean injectJS, boolean requiresValue) {
            myHasName = hasName;
            myInjectJS = injectJS;
            myRequiresValue = requiresValue;
        }

        public boolean injectJS() {
            return myInjectJS;
        }

        public boolean requiresValue() {
            return myRequiresValue;
        }

        @Nullable
        public String getDirectiveName() {
            return myHasName ? name().toLowerCase(Locale.US).replace('_', '-') : null;
        }
    }
}
