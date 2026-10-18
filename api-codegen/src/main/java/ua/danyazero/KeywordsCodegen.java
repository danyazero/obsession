package ua.danyazero;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.lang.model.SourceVersion;

class KeywordsCodegen {
    private static final String SOURCE = "style-keywords.yaml";

    private KeywordsCodegen() {}

    public static List<JavaClass> generate(KeywordsReader.Keywords keywords, Problems problems) {
        var classes = new ArrayList<JavaClass>();
        var names = new HashSet<String>();
        for (var keyword : keywords.keywords()) {
            if (!isIdentifier(keyword.name())) {
                problems.error(SOURCE, "'" + keyword.name() + "' is not a valid Java type name.");
                continue;
            }
            if (!names.add(keyword.name())) {
                problems.error(SOURCE, "'" + keyword.name() + "' is declared twice.");
                continue;
            }

            classes.add(generate(keyword, keywords.sets(), problems));
        }
        return classes;
    }

    private static JavaClass generate(KeywordsReader.Keyword keyword, Map<String, List<String>> sets, Problems problems) {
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
            for (var set : keyword.include()) {
                var included = sets == null ? null : sets.get(set);
                if (included == null) {
                    problems.error(SOURCE, "'" + keyword.name() + "' includes set '" + set + "', which is not declared.");
                    continue;
                }
                constants.addAll(included);
            }
        }

        validate(keyword, constants, problems);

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

    private static void validate(KeywordsReader.Keyword keyword, List<String> constants, Problems problems) {
        var seen = new HashSet<String>();
        for (var constant : constants) {
            if (!isIdentifier(constant)) {
                problems.error(SOURCE, "'" + keyword.name() + "." + constant + "' is not a valid Java constant name.");
            } else if (!seen.add(constant)) {
                problems.error(SOURCE, "'" + keyword.name() + "." + constant + "' is declared twice.");
            }
        }

        if (keyword.css() == null) return;

        keyword.css().keySet().stream()
                .filter(constant -> !seen.contains(constant))
                .forEach(constant -> problems.error(SOURCE, "'" + keyword.name() + "' gives css for '" + constant
                        + "', which is not one of its constants."));
    }

    private static boolean isIdentifier(String name) {
        return SourceVersion.isIdentifier(name) && !SourceVersion.isKeyword(name);
    }

    private static String kebab(String constant) {
        return constant.toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
