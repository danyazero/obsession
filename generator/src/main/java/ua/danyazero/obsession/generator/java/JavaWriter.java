package ua.danyazero.obsession.generator.java;

import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.generator.names.ClassName;

import java.util.*;
import java.util.stream.Collectors;

public final class JavaWriter {

    private static final String INDENT = "    ";

    private final ClassName name;
    private final StringBuilder body = new StringBuilder();
    private final TreeSet<String> imports = new TreeSet<>();
    private final List<String> constants = new ArrayList<>();
    private final Map<String, String> simpleNames = new HashMap<>();

    private int depth = 1;
    private String implemented;
    private boolean lineStart = true;

    public JavaWriter(ClassName name) {
        this.name = name;
        simpleNames.put(name.simpleName(), name.qualifiedName());
    }

    public String type(TypeRef type) {
        return switch (type) {
            case TypeRef.Primitive primitive -> primitive.text();
            case TypeRef.Declared declared when declared.arguments().isEmpty() -> raw(declared);
            case TypeRef.Declared declared -> declared.arguments().stream()
                    .map(this::type)
                    .collect(Collectors.joining(", ", raw(declared) + "<", ">"));
            case TypeRef.Array(var component) -> type(component) + "[]";
            case TypeRef.Wildcard wildcard when wildcard.isUnbounded() -> "?";
            case TypeRef.Wildcard(var bound, var limit) -> "? " + bound.keyword() + " " + type(limit);
            case TypeRef.Null ignored -> throw new IllegalArgumentException("Java has no name for the type of null");
        };
    }

    public String raw(TypeRef.Declared type) {
        return type.packageName().isEmpty() ? type.name() : imported(type.qualifiedName());
    }

    public String type(String className) {
        return className.indexOf('.') < 0 || isNestedInTheUnnamedPackage(className) ? className : imported(className);
    }

    private String imported(String className) {
        var dot = className.lastIndexOf('.');
        var packageName = className.substring(0, dot);
        var simpleName = className.substring(dot + 1);
        var known = simpleNames.putIfAbsent(simpleName, className);
        if (known != null && !known.equals(className)) return className;

        if (!packageName.equals(name.packageName()) && !packageName.equals("java.lang")) imports.add(className);

        return simpleName;
    }

    public JavaWriter implement(String qualifiedName) {
        implemented = type(qualifiedName);

        return this;
    }

    public String constant(String type, String initializer) {
        var constant = "C" + constants.size();
        constants.add("private static final " + type + " " + constant + " = " + initializer + ";");

        return constant;
    }

    public JavaWriter write(String text) {
        if (text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("Text has a line break: " + text);
        }
        if (text.isEmpty()) return this;

        if (lineStart) body.repeat(INDENT, depth);
        body.append(text);
        lineStart = false;

        return this;
    }

    public JavaWriter code(String text) {
        var lines = text.split("\r\n|\r|\n", -1);
        write(lines[0]);

        var common = commonIndent(lines);
        for (int i = 1; i < lines.length; i++) {
            newLine();
            var line = lines[i];
            write(line.isBlank() ? "" : line.substring(common.length()));
        }

        return this;
    }

    public JavaWriter line(String text) {
        return write(text).newLine();
    }

    public JavaWriter newLine() {
        body.append('\n');
        lineStart = true;

        return this;
    }

    public JavaWriter open(String head) {
        line(head);
        depth++;

        return this;
    }

    public JavaWriter close(String tail) {
        if (depth == 1) {
            throw new IllegalStateException("There is no open block to close with: " + tail);
        }
        depth--;

        return line(tail);
    }

    public JavaWriter reopen(String text) {
        close(text);
        depth++;

        return this;
    }

    public String finish() {
        if (depth != 1) {
            throw new IllegalStateException((depth - 1) + " blocks are not closed");
        }
        if (!lineStart) newLine();

        var out = new StringBuilder();
        if (!name.packageName().isEmpty()) out.append("package ").append(name.packageName()).append(";\n\n");
        for (var imported : imports) {
            out.append("import ").append(imported).append(";\n");
        }
        if (!imports.isEmpty()) out.append('\n');

        out.append("public final class ").append(name.simpleName());
        if (implemented != null) out.append(" implements ").append(implemented);
        out.append(" {\n\n");
        for (var constant : constants) {
            out.append(INDENT).append(constant).append('\n');
        }
        if (!constants.isEmpty()) out.append('\n');
        out.append(INDENT).append(implemented == null ? "private " : "public ").append(name.simpleName()).append("() { }\n");
        if (!body.isEmpty()) out.append('\n').append(body);

        return out.append("}\n").toString();
    }

    public static String string(String value) {
        var literal = new StringBuilder(value.length() + 2).append('"');
        for (int i = 0; i < value.length(); i++) {
            var c = value.charAt(i);
            switch (c) {
                case '"' -> literal.append("\\\"");
                case '\\' -> literal.append("\\\\");
                case '\n' -> literal.append("\\n");
                case '\r' -> literal.append("\\r");
                case '\t' -> literal.append("\\t");
                default -> {
                    if (c < 0x20) literal.append(String.format("\\%03o", (int) c));
                    else if (c < 0x7f) literal.append(c);
                    else literal.append(String.format("\\u%04x", (int) c));
                }
            }
        }

        return literal.append('"').toString();
    }

    private static String commonIndent(String[] lines) {
        String common = null;
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].isBlank()) continue;

            var indent = lines[i].substring(0, lines[i].length() - lines[i].stripLeading().length());
            if (common == null) {
                common = indent;
            } else {
                var length = 0;
                while (
                        length < common.length()
                        && length < indent.length()
                        && common.charAt(length) == indent.charAt(length)
                ) {
                    length++;
                }
                common = common.substring(0, length);
            }
        }

        return common == null ? "" : common;
    }

    private boolean isNestedInTheUnnamedPackage(String qualifiedName) {
        return name.packageName().isEmpty() && Character.isUpperCase(qualifiedName.charAt(0));
    }
}
