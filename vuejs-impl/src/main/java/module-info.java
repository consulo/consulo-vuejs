import org.jspecify.annotations.NullMarked;

@NullMarked
module consulo.vuejs.impl {
    requires consulo.application.api;
    requires consulo.base.icon.library;
    requires consulo.language.api;
    requires consulo.language.impl;
    requires consulo.language.editor.api;
    requires consulo.localize.api;
    requires consulo.ui.api;
    requires consulo.virtual.file.system.api;

    requires consulo.module.api;
    requires consulo.module.content.api;
    requires consulo.module.creation.api;
    requires consulo.application.content.api;
    requires consulo.disposer.api;
    requires consulo.ui.ex.api;
    requires consulo.nodejs.api;
    requires consulo.file.template.api;
    requires consulo.ide.api;

    requires consulo.javascript.base.api;
    requires consulo.javascript.base.impl;
    requires consulo.javascript.typescript.impl;
    requires consulo.javascript.ecmascript.impl;
    requires com.intellij.xml.api;
    requires com.intellij.xml.html.api;
    requires com.intellij.xml.editor.api;
    requires com.intellij.xml;
    requires consulo.css.xstylesheet.api;

    exports consulo.vuejs.icon;
    exports consulo.vuejs.localize;
    exports org.jetbrains.vuejs;
    exports org.jetbrains.vuejs.cli;
    exports org.jetbrains.vuejs.codeInsight;
    exports org.jetbrains.vuejs.codeInsight.attributes;
    exports org.jetbrains.vuejs.codeInsight.refs;
    exports org.jetbrains.vuejs.index;
    exports org.jetbrains.vuejs.model;
    exports org.jetbrains.vuejs.model.webTypes;
    exports org.jetbrains.vuejs.util;
    exports org.jetbrains.vuejs.codeInsight.tags;
    exports org.jetbrains.vuejs.inspections;
    exports org.jetbrains.vuejs.lang.expr;
    exports org.jetbrains.vuejs.lang.expr.parser;
    exports org.jetbrains.vuejs.lang.expr.psi;
    exports org.jetbrains.vuejs.lang.expr.psi.impl;
    exports org.jetbrains.vuejs.lang.html;
    exports org.jetbrains.vuejs.libraries.nuxt;
    exports org.jetbrains.vuejs.lang.html.lexer;
    exports org.jetbrains.vuejs.lang.html.parser;
    exports org.jetbrains.vuejs.lang.html.highlighting;
    exports org.jetbrains.vuejs.module.extension;
}
