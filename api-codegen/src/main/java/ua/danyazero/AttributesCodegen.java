package ua.danyazero;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

class AttributesCodegen {
    static final String PACKAGE = "ua.danyazero.obsession.api.attributes";

    private static final String ANY_GROUP = "*";

    private AttributesCodegen() { }

    public static Collection<JavaClass> generate(List<AttributesReader.Attribute> attributes) {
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

        return classes.values();
    }

    private static JavaClass baseClass(Map<String, JavaClass> classes) {
        var base = declare(classes, "Attributes",
                "package " + PACKAGE + ";\n\nimport ua.danyazero.obsession.api.style.Style;\n\n"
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

        out.append("\t@AttributeDetails(value = \"").append(attribute.html()).append("\", jsValue = \"").append(attribute.js()).append("\"");
        if (attribute.attributeType() != null) {
            out.append(", type = AttributeType.").append(attribute.attributeType());
        }
        if (attribute.role() != null) {
            out.append(", role = AttributeRole.").append(attribute.role());
        }
        if (Boolean.FALSE.equals(attribute.presence())) {
            out.append(", presence = false");
        }
        out.append(")\n");

        out.append("\tpublic ").append(target.self()).append(" ").append(attribute.method())
                .append("(").append(attribute.type()).append(" ").append(attribute.method()).append(") {\n")
                .append("\t\treturn self();\n")
                .append("\t}\n\n");

        target.add(out.toString());
    }

    private static String header() {
        return "package " + PACKAGE + ";\n\n"
                + "import ua.danyazero.obsession.api.dom.HTMLElement;\n\n";
    }
}
