package ua.danyazero.obsession.api.js;

import com.sun.source.util.JavacTask;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class WidgetApiTest {

    private static final String HEADER = """
            import ua.danyazero.obsession.api.dom.*;
            import ua.danyazero.obsession.api.elements.StaticElements;
            import ua.danyazero.obsession.api.js.*;
            import ua.danyazero.obsession.api.view.*;
            import static ua.danyazero.obsession.api.elements.ReactiveElements.*;

            class T {
                interface LineChart extends Widget { String imageUri(); }
                interface BarChart extends Widget { }

                static native Widget plain(HTMLElement el, int[] points);
                static native LineChart line(HTMLElement el, int[] points);
                static native BarChart bar(HTMLElement el, int[] points);
                static native Widget picker(HTMLInputElement el);

                final int[] points = {1, 2};
                final WidgetRef<LineChart> chart = new WidgetRef<>();
            """;

    @ParameterizedTest
    @ValueSource(strings = {
            "ReactiveView v = div(it -> it.cls(\"chart\").mount(el -> plain(el, points)));",
            "ReactiveView v = div(it -> it.mount(el -> line(el, points)).cls(\"chart\"));",
            "ReactiveView v = div(it -> it.mount(chart, el -> line(el, points)).onClick(() -> { }));",
            "ReactiveView v = input(it -> it.placeholder(\"Date\").mount(el -> picker(el)));",
            "String image() { return chart.get().imageUri(); }"
    })
    void widget_isAccepted(String member) throws IOException {
        assertEquals(List.of(), errorsOf(member));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "ReactiveView v = div(it -> it.mount(chart, el -> bar(el, points)));",
            "ReactiveView v = div(it -> it.mount(chart, el -> plain(el, points)));",
            "ReactiveView v = div(it -> it.mount(el -> \"chart\"));",
            "ReactiveView v = div(it -> it.mount(el -> picker(el)));",
            "StaticView v = StaticElements.div(it -> it.mount(el -> plain(el, points)));",
            "WidgetRef<String> text;"
    })
    void wrongWidget_isRejectedByJavac(String member) throws IOException {
        var errors = errorsOf(member);

        assertEquals(1, errors.size(), errors.toString());
    }

    @Test
    void reference_isEmptyOnTheServer() {
        assertNull(new WidgetRef<>().get());
    }

    private static List<String> errorsOf(String member) throws IOException {
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        var file = new SimpleJavaFileObject(URI.create("string:///T.java"), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return HEADER + member + "}";
            }
        };
        var options = List.of("-proc:none", "-classpath", System.getProperty("java.class.path"));
        var task = (JavacTask) ToolProvider.getSystemJavaCompiler().getTask(null, null, diagnostics, options, null, List.of(file));
        task.analyze();

        return diagnostics.getDiagnostics().stream()
                .filter(it -> it.getKind() == Diagnostic.Kind.ERROR)
                .map(it -> it.getMessage(null))
                .toList();
    }
}
