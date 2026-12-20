package ua.danyazero;

import java.util.HashSet;
import java.util.List;

class ElementsCodegen {
    private static final String SOURCE = "elements.yaml";

    private ElementsCodegen() {
    }

    public static void validate(List<ElementsReader.Element> elements, Problems problems) {
        var tags = new HashSet<String>();
        for (var element : elements) {
            if (!tags.add(element.tag())) {
                problems.error(SOURCE, "'" + element.tag() + "' is declared twice.");
            }
        }
    }

    public static String generateStatic(List<ElementsReader.Element> elements) {
        return generate(elements, "StaticElements", "StaticView", "StaticChild", false);
    }

    public static String generateReactive(List<ElementsReader.Element> elements) {
        return generate(elements, "ReactiveElements", "ReactiveView", "ReactiveChild", true);
    }

    private static String generate(List<ElementsReader.Element> elements, String className, String returnType, String childType, boolean reactive) {
        var out = new StringBuilder();

        imports(out, returnType, childType);
        out.append("public class ").append(className).append(" {\n\n");

        for (var element : elements) {
            emptyTemplate(out, element, returnType);
            attributesOnlyTemplate(out, element, returnType, reactive);
            if (element.kind().equals("VOID")) continue;

            defaultTemplate(out, element, returnType, reactive, childType);
            templateWithoutAttributes(out, element, returnType, childType);
            defaultListTemplate(out, element, returnType, reactive, childType);
            listTemplate(out, element, returnType, childType);
        }

        out.append("}");

        return out.toString();
    }

    private static void emptyTemplate(StringBuilder out, ElementsReader.Element element, String returnType) {
        annotation(out, element);
        out.append("\t");
        modifiers(out);

        out.append(returnType).append(" ").append(element.tag());

        out.append("(");
        out.append(")");

        methodBody(out);
    }

    private static void attributesOnlyTemplate(StringBuilder out, ElementsReader.Element element, String returnType, boolean reactive) {
        annotation(out, element);
        out.append("\t");
        modifiers(out);

        out.append(returnType).append(" ").append(element.tag());

        out.append("(");
        attributes(out, element, reactive);
        out.append(")");

        methodBody(out);
    }

    private static void defaultTemplate(StringBuilder out, ElementsReader.Element element, String returnType, boolean reactive, String childType) {
        annotation(out, element);
        out.append("\t");
        modifiers(out);

        out.append(returnType).append(" ").append(element.tag());

        out.append("(");
        attributes(out, element, reactive);
        out.append(", ");
        children(out, childType);
        out.append(")");

        methodBody(out);
    }

    private static void templateWithoutAttributes(StringBuilder out, ElementsReader.Element element, String returnType, String childType) {
        annotation(out, element);
        out.append("\t");
        modifiers(out);

        out.append(returnType).append(" ").append(element.tag());

        out.append("(");
        children(out, childType);
        out.append(")");
        methodBody(out);
    }

    private static void defaultListTemplate(StringBuilder out, ElementsReader.Element element, String returnType, boolean reactive, String childType) {
        annotation(out, element);
        out.append("\t");
        modifiers(out);
        methodGeneric(out, childType);
        out.append(returnType).append(" ").append(element.tag());

        out.append("(");
        attributes(out, element, reactive);
        out.append(", ");
        Type.write(out, "List", "T");
        out.append(" children");
        out.append(")");
        methodBody(out);
    }

    private static void listTemplate(StringBuilder out, ElementsReader.Element element, String returnType, String childType) {
        annotation(out, element);
        out.append("\t");
        modifiers(out);
        methodGeneric(out, childType);
        out.append(returnType).append(" ").append(element.tag());

        out.append("(");
        Type.write(out, "List", "T");
        out.append(" children");
        out.append(")");
        methodBody(out);
    }

    private static void annotation(StringBuilder out, ElementsReader.Element element) {
        out.append("\t@ElementFactory(value = \"").append(element.tag()).append("\", kind = TagKind.").append(element.kind()).append(")\n");
    }

    private static void attributes(StringBuilder out, ElementsReader.Element element, boolean reactive) {
        var attribute = reactive ? element.reactiveAttribute() : element.attribute();
        if (element.eventType() == null) {
            Type.write(out, "Consumer", attribute);
        } else {
            Type.write(out, "Consumer", attribute, element.eventType());
        }
        out.append(" attribute");
    }

    private static void children(StringBuilder out, String childType) {
        out.append(childType).append("... children");
    }

    private static void modifiers(StringBuilder out) {
        out.append("public static ");
    }

    private static void methodGeneric(StringBuilder out, String of) {
        out.append("<T extends ").append(of).append("> ");
    }

    private static void methodBody(StringBuilder out) {
        out.append(" {\n\t\tthrow new AssertException(\"Element factories are compiled, never executed\");\n\t}\n\n");
    }

    private static void imports(StringBuilder out, String returnType, String childType) {
        out
                .append("package ua.danyazero.obsession.api.elements;\n\n")
                .append("import ua.danyazero.obsession.api.attributes.*;\n")
                .append("import ua.danyazero.obsession.api.dom.*;\n")
                .append("import ua.danyazero.obsession.blueprint.expression.TagKind;\n")
                .append("import ua.danyazero.obsession.api.view.").append(childType).append(";\n")
                .append("import ua.danyazero.obsession.api.view.").append(returnType).append(";\n")
                .append("import java.util.List;\n")
                .append("import java.util.function.Consumer;\n\n");
    }
}
