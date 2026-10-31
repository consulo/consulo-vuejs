package org.jetbrains.vuejs.model.webTypes;

import consulo.annotation.component.ExtensionImpl;
import consulo.language.editor.documentation.UnrestrictedDocumentationProvider;
import consulo.language.psi.PsiElement;
import consulo.util.lang.StringUtil;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The documentation of the symbols of web-types (the built-ins of Vue, the components / props of libraries; JetBrains
 * renders them through PolySymbols): the description (markdown: paragraphs, {@code `code`}, {@code **bold**},
 * {@code [links](url)}), the deprecation and the {@code doc-url}.
 */
@ExtensionImpl
public class VueWebTypesDocumentationProvider implements UnrestrictedDocumentationProvider {
    private static final Pattern CODE = Pattern.compile("`([^`]+)`");
    private static final Pattern BOLD = Pattern.compile("\\*\\*([^*]+)\\*\\*");
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)]\\(([^)\\s]+)\\)");

    @Nullable
    @Override
    public String generateDoc(PsiElement element, @Nullable PsiElement originalElement) {
        if (!(element instanceof VueWebTypesSymbol symbol)) {
            return null;
        }
        return render(symbol.getName(), symbol.getInfo());
    }

    @Nullable
    @Override
    public String getQuickNavigateInfo(PsiElement element, PsiElement originalElement) {
        return element instanceof VueWebTypesSymbol symbol ? StringUtil.escapeXmlEntities(symbol.getName()) : null;
    }

    @Nullable
    @Override
    public List<String> getUrlFor(PsiElement element, PsiElement originalElement) {
        String url = element instanceof VueWebTypesSymbol symbol ? symbol.getInfo().docUrl() : null;
        return url != null ? List.of(url) : null;
    }

    static String render(String name, VueWebTypesInfo info) {
        StringBuilder result = new StringBuilder("<div class='definition'><pre><b>").append(StringUtil.escapeXmlEntities(name)).append("</b></pre></div>");
        result.append("<div class='content'>");
        if (info.deprecated()) {
            result.append("<p><b>Deprecated</b></p>");
        }
        String description = info.description();
        if (description != null) {
            for (String paragraph : description.split("\\n\\s*\\n")) {
                result.append("<p>").append(markdown(paragraph.trim())).append("</p>");
            }
        }
        String docUrl = info.docUrl();
        if (docUrl != null) {
            String escaped = StringUtil.escapeXmlEntities(docUrl);
            result.append("<p><a href='").append(escaped).append("'>").append(escaped).append("</a></p>");
        }
        return result.append("</div>").toString();
    }

    /**
     * The inline markdown of a paragraph, the rest escaped.
     */
    static String markdown(String text) {
        String html = StringUtil.escapeXmlEntities(text);
        html = replace(CODE, html, matcher -> "<code>" + matcher.group(1) + "</code>");
        html = replace(BOLD, html, matcher -> "<b>" + matcher.group(1) + "</b>");
        html = replace(LINK, html, matcher -> "<a href='" + matcher.group(2) + "'>" + matcher.group(1) + "</a>");
        return html.replace("\n", " ");
    }

    private static String replace(Pattern pattern, String text, java.util.function.Function<Matcher, String> replacement) {
        Matcher matcher = pattern.matcher(text);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement.apply(matcher)));
        }
        matcher.appendTail(result);
        return result.toString();
    }
}
