package ua.danyazero;

import java.util.List;
import java.util.stream.Collectors;


class StylesCodegen {
    static final String PACKAGE = "ua.danyazero.obsession.api.style";

    private static final String SOURCE = "styles.yaml";

    private StylesCodegen() {}

    public static JavaClass generate(List<StylesReader.Property> properties, Longhands longhands, Problems problems) {
        var header = "package " + PACKAGE + ";\n\n"
                + "public abstract class StyleProperties<S extends StyleProperties<S>> {\n\n";
        var declared = new JavaClass(PACKAGE, "StyleProperties", header, "S");

        declared.add("""
                \t@SuppressWarnings("unchecked")
                \tprotected S self() {
                \t\treturn (S) this;
                \t}

                """);

        for (var property : properties) {
            var annotation = annotation(property, longhands.closureOf(property.property()));
            for (var form : forms(property.forms())) {
                if (!typed(form, property.value())) {
                    problems.error(SOURCE, property.method() + ": form " + form + " has untyped parameters and no 'value'.");
                    continue;
                }

                declared.add(annotation
                        + "\tpublic S " + property.method() + "(" + Parameter.declarations(form, property.value()) + ") {\n"
                        + "\t\treturn self();\n"
                        + "\t}\n\n");
            }
        }

        return declared;
    }

    private static String annotation(StylesReader.Property property, List<String> longhands) {
        if (longhands.isEmpty() && property.separator() == null) {
            return "\t@CssProperty(\"" + property.property() + "\")\n";
        }

        var out = new StringBuilder("\t@CssProperty(value = \"").append(property.property()).append("\"");
        if (property.separator() != null) {
            out.append(", separator = \"").append(property.separator()).append("\"");
        }
        if (!longhands.isEmpty()) {
            out.append(", longhands = {\"").append(String.join("\", \"", longhands)).append("\"}");
        }
        return out.append(")\n").toString();
    }

    static boolean typed(List<String> form, String value) {
        return value != null || form.stream().allMatch(entry -> entry.contains(":"));
    }

    static List<List<String>> forms(List<List<String>> forms) {
        return forms == null ? List.of(List.of("value")) : forms;
    }

    record Parameter(String name, String type) {

        static List<Parameter> of(List<String> form, String value) {
            return form.stream().map(entry -> {
                var parts = entry.split(":");
                return new Parameter(parts[0].trim(), parts.length > 1 ? parts[1].trim() : value);
            }).toList();
        }

        static String declarations(List<String> form, String value) {
            return of(form, value).stream()
                    .map(parameter -> parameter.type() + " " + parameter.name())
                    .collect(Collectors.joining(", "));
        }
    }
}
