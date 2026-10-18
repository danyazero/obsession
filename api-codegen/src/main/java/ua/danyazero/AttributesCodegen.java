package ua.danyazero;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

class AttributesCodegen {
    static final String PACKAGE = "ua.danyazero.obsession.api.attributes";

    private static final String ANY_GROUP = "*";
    private static boolean hasError = false;

    private AttributesCodegen() { }

    public static Collection<JavaClass> generate(List<AttributesReader.Attribute> attributes) {
        hasError = false;
        var classes = new LinkedHashMap<String, JavaClass>();
        var base = baseClass(classes);
        reactiveFacade(classes);

        for (var attribute : attributes) {
            if (attribute.on() == null || attribute.on().isEmpty()) {
                throw new IllegalArgumentException("Attribute '" + attribute.method() + "' has no groups in 'on'");
            }

            for (var group : attribute.on()) {
                if (group.equals(ANY_GROUP)) {
                    add(base, attribute);
                    continue;
                }
                add(staticClass(classes, group), attribute);
                add(reactiveClass(classes, group), attribute);
            }
        }

        if (hasError) throw new IllegalStateException();

        return classes.values();
    }

    private static JavaClass baseClass(Map<String, JavaClass> classes) {
        var base = declare(classes, "Attributes",
                "package " + PACKAGE + ";\n\nimport ua.danyazero.obsession.api.style.Style;\nimport ua.danyazero.obsession.blueprint.AttributeKind;\n\n"
                        + "public class Attributes<T extends Attributes<T>> {\n\n",
                "T");

        base.add("""
                \t@SuppressWarnings("unchecked")
                \tpublic T self() {
                \t\treturn (T) this;
                \t}

                """);

        return base;
    }

    private static void reactiveFacade(Map<String, JavaClass> classes) {
        declare(classes, "ReactiveAttributes",
                header() + "public class ReactiveAttributes<T extends HTMLElement>\n\t\textends ReactiveElementAttributes<T, ReactiveAttributes<T>> {\n\n",
                "ReactiveAttributes<T>");
    }

    private static JavaClass staticClass(Map<String, JavaClass> classes, String group) {
        var name = group + "Attributes";
        return classes.containsKey(name) ? classes.get(name) : declare(classes, name,
                header() + "public class " + name + " extends Attributes<" + name + "> {\n\n",
                name);
    }

    private static JavaClass reactiveClass(Map<String, JavaClass> classes, String group) {
        var name = "Reactive" + group + "Attributes";
        return classes.containsKey(name) ? classes.get(name) : declare(classes, name,
                header() + "public class " + name + "<T extends HTMLElement>\n\t\textends ReactiveElementAttributes<T, " + name + "<T>> {\n\n",
                name + "<T>");
    }

    private static JavaClass declare(Map<String, JavaClass> classes, String name, String header, String self) {
        var declared = new JavaClass(PACKAGE, name, header, self);
        classes.put(name, declared);
        return declared;
    }

    private static void add(JavaClass target, AttributesReader.Attribute attribute) {
        var out = new StringBuilder();

        if (attribute.type() != null) {
            if (attribute.kind() != null && attribute.kind().equals("BOOLEAN") && !attribute.type().equals("boolean")) {
                System.err.println("Error: Attribute method '" + target.name() + "." + attribute.method() + "' marked as BOOLEAN, but has '" + attribute.type() + "' parameter.");
                hasError = true;
                return;
            } else if (attribute.kind() == null && attribute.type().equals("boolean")) {
                System.err.println("Warning: Attribute method '" + target.name() + "." + attribute.method() + "' has '" + attribute.type() + "' parameter and should be marked as BOOLEAN");
            }
        }
                
        out.append("\t@AttributeDetails(value = \"").append(attribute.html()).append("\", jsValue = \"").append(attribute.js()).append("\"");
        if (attribute.attributeType() != null) {
            out.append(", type = AttributeType.").append(attribute.attributeType());
        }
        if (attribute.kind() != null) {
            out.append(", kind = AttributeKind.").append(attribute.kind());

        }
        out.append(")\n");

        out.append("\tpublic ").append(target.self()).append(" ").append(attribute.method());

        if (attribute.type() == null) out.append("() {\n");
        else out.append("(").append(attribute.type()).append(" ").append(attribute.method()).append(") {\n");

        out.append("\t\treturn self();\n").append("\t}\n\n");

        target.add(out.toString());
    }

    private static String header() {
        return "package " + PACKAGE + ";\n\n"
                + "import ua.danyazero.obsession.api.dom.HTMLElement;\nimport ua.danyazero.obsession.blueprint.AttributeKind;\n\n";
    }
}
