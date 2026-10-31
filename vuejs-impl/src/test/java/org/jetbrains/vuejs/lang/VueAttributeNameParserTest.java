// Copyright 2000-2019 JetBrains s.r.o. Use of this source code is governed by the Apache 2.0 license that can be found in the LICENSE file.
package org.jetbrains.vuejs.lang;

import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser.VueAttributeInfo;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser.VueAttributeKind;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser.VueDirectiveInfo;
import org.jetbrains.vuejs.codeInsight.attributes.VueAttributeNameParser.VueDirectiveKind;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * Port of JetBrains' {@code VueAttributeNameParserTest}.
 */
public class VueAttributeNameParserTest {
    @Test
    public void testPlainAttributes() {
        expectAttribute("foo", "foo", VueAttributeKind.PLAIN, Set.of(), false, true, null, false);
        expectAttribute("foo.a.bbb.c", "foo", VueAttributeKind.PLAIN, Set.of("a", "bbb", "c"), false, false, null, false);

        expectAttribute("foo:bar", "foo:bar", VueAttributeKind.PLAIN, Set.of(), false, true, null, false);
        expectAttribute("foo:bar.a", "foo:bar", VueAttributeKind.PLAIN, Set.of("a"), false, false, null, false);

        expectAttribute("foo-bar", "foo-bar", VueAttributeKind.PLAIN, Set.of(), false, true, null, false);
        expectAttribute("foo-bar.a", "foo-bar", VueAttributeKind.PLAIN, Set.of("a"), false, false, null, false);
        expectAttribute("foo-bar.a.", "foo-bar", VueAttributeKind.PLAIN, Set.of("a", ""), false, false, null, false);
        expectAttribute("foo-bar.", "foo-bar", VueAttributeKind.PLAIN, Set.of(""), false, false, null, false);
        expectAttribute("foo-bar..", "foo-bar", VueAttributeKind.PLAIN, Set.of(""), false, false, null, false);
        expectAttribute("foo-bar..a...b..", "foo-bar", VueAttributeKind.PLAIN, Set.of("", "a", "b"), false, false, null, false);

        // special attributes
        expectAttribute("slot", "slot", VueAttributeKind.SLOT, Set.of(), false, true, null, false);
        expectAttribute("ref", "ref", VueAttributeKind.REF, Set.of(), false, true, null, false);
        expectAttribute("slot-scope", "slot-scope", VueAttributeKind.SLOT_SCOPE, Set.of(), true, true, null, false);
        expectAttribute("scope", "scope", VueAttributeKind.PLAIN, Set.of(), false, true, null, false);
        expectAttribute("scope", "scope", VueAttributeKind.SCOPE, Set.of(), true, true, "template", false);

        // contextual attributes within non valid context
        expectAttribute("scoped", "scoped", VueAttributeKind.PLAIN, Set.of(), false, true, null, false);
        expectAttribute("module", "module", VueAttributeKind.PLAIN, Set.of(), false, true, null, false);
        expectAttribute("src", "src", VueAttributeKind.PLAIN, Set.of(), false, true, null, false);
        expectAttribute("functional", "functional", VueAttributeKind.PLAIN, Set.of(), false, true, null, false);

        // contextual attributes within valid contexts
        expectAttribute("scoped", "scoped", VueAttributeKind.STYLE_SCOPED, Set.of(), false, false, "style", true);
        expectAttribute("module", "module", VueAttributeKind.STYLE_MODULE, Set.of(), false, false, "style", true);
        expectAttribute("functional", "functional", VueAttributeKind.TEMPLATE_FUNCTIONAL, Set.of(), false, false, "template", true);


        expectAttribute("id", "id", VueAttributeKind.PLAIN, Set.of(), false, true, null, false);
        expectAttribute("id", "id", VueAttributeKind.SCRIPT_ID, Set.of(), false, true, "script", true);
        expectAttribute("id", "id", VueAttributeKind.SCRIPT_ID, Set.of(), false, true, "script", false);

        expectAttribute("src", "src", VueAttributeKind.TEMPLATE_SRC, Set.of(), false, true, "template", true);
        expectAttribute("src", "src", VueAttributeKind.SCRIPT_SRC, Set.of(), false, true, "script", true);
        expectAttribute("src", "src", VueAttributeKind.STYLE_SRC, Set.of(), false, true, "style", true);

    }

    @Test
    public void testDirectives() {
        expectDirective("v-foo", "foo", null, VueDirectiveKind.CUSTOM, Set.of(), true, false, false);
        expectDirective("v-foo:arg", "foo", "arg", VueDirectiveKind.CUSTOM, Set.of(), true, false, false);
        expectDirective("v-foo:[arg]", "foo", "[arg]", VueDirectiveKind.CUSTOM, Set.of(), true, false, false);
        expectDirective("v-foo:[arg.a].b", "foo", "[arg.a]", VueDirectiveKind.CUSTOM, Set.of("b"), true, false, false);
        expectDirective("v-foo:[arg[a.b].c].d.e", "foo", "[arg[a.b].c]", VueDirectiveKind.CUSTOM, Set.of("d", "e"), true, false, false);
        expectDirective("v-foo:[{a: b}].c", "foo", "[{a: b}]", VueDirectiveKind.CUSTOM, Set.of("c"), true, false, false);
        expectDirective("v-foo]:[arg.a.b", "foo]", "[arg", VueDirectiveKind.CUSTOM, Set.of("a", "b"), true, false, false);

        expectDirective("v-foo-bar:", "foo-bar", "", VueDirectiveKind.CUSTOM, Set.of(), true, false, false);
        expectDirective("v-foo-bar:.a", "foo-bar", "", VueDirectiveKind.CUSTOM, Set.of("a"), true, false, false);
        expectDirective("v-foo-bar.a", "foo-bar", null, VueDirectiveKind.CUSTOM, Set.of("a"), true, false, false);
        expectDirective("v-foo-bar.a.", "foo-bar", null, VueDirectiveKind.CUSTOM, Set.of("a", ""), true, false, false);
        expectDirective("v-foo-bar:..", "foo-bar", "", VueDirectiveKind.CUSTOM, Set.of(""), true, false, false);
        expectDirective("v-foo:bar..a...b..", "foo", "bar", VueDirectiveKind.CUSTOM, Set.of("", "a", "b"), true, false, false);

        expectDirective("v-@foo", "@foo", null, VueDirectiveKind.CUSTOM, Set.of(), true, false, false);
        expectDirective("v-#foo", "#foo", null, VueDirectiveKind.CUSTOM, Set.of(), true, false, false);
        expectDirective("v-:foo", "", "foo", VueDirectiveKind.CUSTOM, Set.of(), true, false, false);

        // Special directives
        expectDirective("v-bind:a", "bind", "a", VueDirectiveKind.BIND, Set.of(), true, true, false);
        expectDirective(":a", "bind", "a", VueDirectiveKind.BIND, Set.of(), true, true, true);
        expectDirective(":", "bind", "", VueDirectiveKind.BIND, Set.of(), true, true, true);

        expectDirective("v-on:a", "on", "a", VueDirectiveKind.ON, Set.of(), true, true, false);
        expectDirective("@a", "on", "a", VueDirectiveKind.ON, Set.of(), true, true, true);
        expectDirective("@", "on", "", VueDirectiveKind.ON, Set.of(), true, true, true);
        expectDirective("@a.native", "on", "a", VueDirectiveKind.ON, Set.of("native"), true, false, true);

        expectDirective("v-else-if", "else-if", null, VueDirectiveKind.ELSE_IF, Set.of(), true, true, false);
        expectDirective("v-for", "for", null, VueDirectiveKind.FOR, Set.of(), true, true, false);
        expectDirective("v-html", "html", null, VueDirectiveKind.HTML, Set.of(), true, true, false);
        expectDirective("v-if", "if", null, VueDirectiveKind.IF, Set.of(), true, true, false);
        expectDirective("v-model", "model", null, VueDirectiveKind.MODEL, Set.of(), true, true, false);
        expectDirective("v-show", "show", null, VueDirectiveKind.SHOW, Set.of(), true, true, false);
        expectDirective("v-text", "text", null, VueDirectiveKind.TEXT, Set.of(), true, true, false);

        expectDirective("v-slot", "slot", null, VueDirectiveKind.SLOT, Set.of(), true, false, false);
        expectDirective("#header", "slot", "header", VueDirectiveKind.SLOT, Set.of(), true, false, true);
        expectDirective("#", "slot", "", VueDirectiveKind.SLOT, Set.of(), true, false, true);

        // No attribute value directives
        expectDirective("v-cloak", "cloak", null, VueDirectiveKind.CLOAK, Set.of(), false, false, false);
        expectDirective("v-else", "else", null, VueDirectiveKind.ELSE, Set.of(), false, false, false);
        expectDirective("v-once", "once", null, VueDirectiveKind.ONCE, Set.of(), false, false, false);
        expectDirective("v-pre", "pre", null, VueDirectiveKind.PRE, Set.of(), false, false, false);

    }

    private static void expectDirective(String attributeName, String name, @Nullable String arguments, VueDirectiveKind directiveKind,
                                        Set<String> modifiers, boolean injectJS, boolean requiresAttributeValue, boolean isShorthand) {
        expectAttribute(attributeName, name, VueAttributeKind.DIRECTIVE, modifiers, injectJS, requiresAttributeValue, null, false);
        VueDirectiveInfo info = assertInstanceOf(VueDirectiveInfo.class, VueAttributeNameParser.parse(attributeName));
        assertEquals(directiveKind, info.getDirectiveKind(), attributeName + " - wrong directive kind");
        assertEquals(arguments, info.getArguments(), attributeName + " - wrong directive arguments");
        assertEquals(isShorthand, info.isShorthand(), attributeName + " - wrong isShorthand value");
    }

    private static void expectAttribute(String attributeName, String name, VueAttributeKind attributeKind, Set<String> modifiers,
                                        boolean injectJS, boolean requiresAttributeValue, @Nullable String contextTag, boolean isTopLevelTag) {
        VueAttributeInfo info = VueAttributeNameParser.parse(attributeName, contextTag, isTopLevelTag);
        assertEquals(name, info.getName(), attributeName + " - wrong parsed name");
        assertEquals(attributeKind, info.getKind(), attributeName + " - wrong kind");
        assertEquals(modifiers, info.getModifiers(), attributeName + " - wrong modifiers");
        assertEquals(injectJS, info.injectJS(), attributeName + " - wrong injectJS value");
        assertEquals(requiresAttributeValue, info.requiresValue(), attributeName + " - wrong requires attr value");
    }
}
