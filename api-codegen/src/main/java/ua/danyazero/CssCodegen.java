package ua.danyazero;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

class CssCodegen {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\d+)}");

    private CssCodegen() {}

    public static JavaClass generate(FunctionsReader.Functions functions) {
        var header = new StringBuilder()
                .append("package ").append(StylesCodegen.PACKAGE).append(";\n\n")
                .append("import java.util.regex.Pattern;\n\n")
                .append("public final class Css {\n\n");
        functions.patterns().forEach((name, pattern) -> header
                .append("\tpublic static final String ").append(name).append(" = ").append(literal(pattern)).append(";\n"));
        header.append("\n\tprivate Css() {\n\t}\n\n");

        var declared = new JavaClass(StylesCodegen.PACKAGE, "Css", header.toString(), "Css");

        for (var function : functions.functions()) {
            for (var form : StylesCodegen.forms(function.forms())) {
                declared.add(function(function, StylesCodegen.Parameter.of(form, function.value())));
            }
        }

        declared.add("""
                \tprivate static String requireMatch(String value, String pattern) {
                \t\tif (value == null || !Pattern.matches(pattern, value)) {
                \t\t\tthrow new IllegalArgumentException("'" + value + "' does not match " + pattern);
                \t\t}
                \t\treturn value;
                \t}

                """);

        return declared;
    }

    private static String function(FunctionsReader.Function function, List<StylesCodegen.Parameter> parameters) {
        var out = new StringBuilder("\t@CssFormat(");
        if (function.pattern() == null) {
            out.append(literal(function.format()));
        } else {
            out.append("value = ").append(literal(function.format())).append(", pattern = ").append(function.pattern());
        }
        out.append(")\n");

        out.append("\tpublic static ").append(function.returns()).append(" ").append(function.method()).append("(");
        for (int i = 0; i < parameters.size(); i++) {
            out.append(i > 0 ? ", " : "").append(parameters.get(i).type()).append(" ").append(parameters.get(i).name());
        }
        out.append(") {\n")
                .append("\t\treturn new CssText(").append(body(function, parameters)).append(");\n")
                .append("\t}\n\n");

        return out.toString();
    }

    private static String body(FunctionsReader.Function function, List<StylesCodegen.Parameter> parameters) {
        var operands = new ArrayList<String>();
        var matcher = PLACEHOLDER.matcher(function.format());
        int last = 0;
        while (matcher.find()) {
            if (matcher.start() > last) {
                operands.add(literal(function.format().substring(last, matcher.start())));
            }
            operands.add(operand(function, parameters.get(Integer.parseInt(matcher.group(1)))));
            last = matcher.end();
        }
        if (last < function.format().length()) {
            operands.add(literal(function.format().substring(last)));
        }

        if (isNumber(operands.getFirst(), parameters) && (operands.size() == 1 || isNumber(operands.get(1), parameters))) {
            operands.set(0, "String.valueOf(" + operands.getFirst() + ")");
        }
        return String.join(" + ", operands);
    }

    private static String operand(FunctionsReader.Function function, StylesCodegen.Parameter parameter) {
        return switch (parameter.type()) {
            case "String" -> function.pattern() == null
                    ? parameter.name()
                    : "requireMatch(" + parameter.name() + ", " + function.pattern() + ")";
            case "int", "long", "double" -> parameter.name();
            default -> parameter.name() + ".css()";
        };
    }

    private static boolean isNumber(String operand, List<StylesCodegen.Parameter> parameters) {
        return parameters.stream().anyMatch(parameter -> parameter.name().equals(operand)
                && List.of("int", "long", "double").contains(parameter.type()));
    }

    private static String literal(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
