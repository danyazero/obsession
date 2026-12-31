package ua.danyazero;

import java.util.HashSet;
import java.util.List;

class EventsCodegen {
    private static final String SOURCE = "events.yaml";

    private EventsCodegen() {
    }

    public static JavaClass generate(List<EventsReader.Event> events, Problems problems) {
        var out = new StringBuilder();

        imports(out);
        out.append("public class ReactiveElementAttributes<T extends HTMLElement, S extends ReactiveElementAttributes<T, S>> extends Attributes<S> {\n\n");

        var declared = new JavaClass(AttributesCodegen.PACKAGE, "ReactiveElementAttributes", out.toString(), "S");

        var methods = new HashSet<String>();
        for (var event : events) {
            if (!methods.add(event.method())) {
                problems.error(SOURCE, "'" + event.method() + "' is declared twice.");
                continue;
            }

            declared.add(handlerTemplate(event));
            declared.add(browserHandlerTemplate(event));
            declared.add(browserEventHandlerTemplate(event));
            declared.add(serverHandlerTemplate(event));
            declared.add(biServerHandlerTemplate(event));
            declared.add(triServerHandlerTemplate(event));
        }

        declared.add(mountTemplate());
        declared.add(mountWithRefTemplate());

        return declared;
    }

    private static String mountTemplate() {
        return mountAnnotation() + "\tpublic S mount(Function<T, Widget> widget) { return self(); }\n\n";
    }

    private static String mountWithRefTemplate() {
        return mountAnnotation() + "\tpublic <W extends Widget> S mount(WidgetRef<W> ref, Function<T, W> widget) { return self(); }\n\n";
    }

    private static String mountAnnotation() {
        return "\t@AttributeDetails(value = \"mount\", jsValue = \"mount\", type = AttributeType.WIDGET)\n";
    }

    private static String handlerTemplate(EventsReader.Event event) {
        return attributeAnnotation(event) + "\tpublic S " + event.method() + "(Handler handler) { return self(); }\n\n";
    }

    private static String browserHandlerTemplate(EventsReader.Event event) {
        return attributeAnnotation(event) + "\tpublic S " + event.method() + "(BrowserHandler handler) { return self(); }\n\n";
    }

    private static String browserEventHandlerTemplate(EventsReader.Event event) {
        return attributeAnnotation(event) + "\tpublic S " + event.method() + "(BrowserEventHandler<T> handler) { return self(); }\n\n";
    }

    private static String serverHandlerTemplate(EventsReader.Event event) {
        return attributeAnnotation(event) + "\tpublic <A> S " + event.method() + "(UnaryHandler<A> handler) { return self(); }\n\n";
    }

    private static String biServerHandlerTemplate(EventsReader.Event event) {
        return attributeAnnotation(event) + "\tpublic <A, B> S " + event.method() + "(BiServerHandler<A, B> handler) { return self(); }\n\n";
    }

    private static String triServerHandlerTemplate(EventsReader.Event event) {
        return attributeAnnotation(event) + "\tpublic <A, B, C> S " + event.method() + "(TriServerHandler<A, B, C> handler) { return self(); }\n\n";
    }

    private static String attributeAnnotation(EventsReader.Event event) {
        return "\t@AttributeDetails(value = \"" + event.html()
               + "\", jsValue = \"" + event.js()
               + "\", type = AttributeType.EVENT"
               + (event.delegated() ? ", delegated = true" : "")
                + ")\n";
    }

    private static void imports(StringBuilder out) {
        out
                .append("package ").append(AttributesCodegen.PACKAGE).append(";\n\n")
                .append("import ua.danyazero.obsession.api.action.*;\n")
                .append("import ua.danyazero.obsession.api.dom.HTMLElement;\n")
                .append("import ua.danyazero.obsession.api.js.Widget;\n")
                .append("import ua.danyazero.obsession.api.js.WidgetRef;\n\n")
                .append("import java.util.function.Function;\n\n");
    }
}
