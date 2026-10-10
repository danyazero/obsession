package ua.danyazero;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

class KeywordsCodegen {
    private KeywordsCodegen() {}

    public static List<JavaClass> generate(KeywordsReader.Keywords keywords) {
        var classes = new ArrayList<JavaClass>();
        for (var keyword : keywords.keywords()) {
            classes.add(generate(keyword, keywords.sets()));
        }
        return classes;
    }

    private static JavaClass generate(KeywordsReader.Keyword keyword, Map<String, List<String>> sets) {
        var interfaces = new ArrayList<>(List.of("Keyword"));
        if (keyword.interfaces() != null) {
            interfaces.addAll(keyword.interfaces());
        }

        var header = "package " + StylesCodegen.PACKAGE + ";\n\n"
                + "public enum " + keyword.name() + " implements " + String.join(", ", interfaces) + " {\n";
        var declared = new JavaClass(StylesCodegen.PACKAGE, keyword.name(), header, keyword.name());

        var constants = new ArrayList<String>();
        if (keyword.values() != null) {
            constants.addAll(keyword.values());
        }
        if (keyword.include() != null) {
            keyword.include().forEach(set -> constants.addAll(sets.get(set)));
        }

        var css = keyword.css() == null ? Map.<String, String>of() : keyword.css();
        var out = new StringBuilder();
        for (int i = 0; i < constants.size(); i++) {
            var constant = constants.get(i);
            out.append('\t');
            if (css.containsKey(constant)) {
                out.append("@CssKeyword(\"").append(css.get(constant)).append("\") ");
            }
            out.append(constant);
            if (!css.isEmpty()) {
                out.append("(\"").append(css.getOrDefault(constant, kebab(constant))).append("\")");
            }
            out.append(i < constants.size() - 1 ? ",\n" : css.isEmpty() ? "\n" : ";\n");
        }

        if (!css.isEmpty()) {
            out.append("\n\tprivate final String css;\n\n")
                    .append('\t').append(keyword.name()).append("(String css) {\n")
                    .append("\t\tthis.css = css;\n")
                    .append("\t}\n\n")
                    .append("\t@Override\n")
                    .append("\tpublic String css() {\n")
                    .append("\t\treturn css;\n")
                    .append("\t}\n");
        }

        declared.add(out.toString());
        return declared;
    }

    private static String kebab(String constant) {
        return constant.toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
