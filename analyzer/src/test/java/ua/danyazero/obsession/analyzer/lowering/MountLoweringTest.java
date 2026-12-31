package ua.danyazero.obsession.analyzer.lowering;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import ua.danyazero.obsession.analyzer.Lowerings;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.JsExport;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class MountLoweringTest {

    private static final String SOURCE = """
            import static ua.danyazero.obsession.api.elements.ReactiveElements.*;
            import java.util.*;
            import java.util.function.*;
            import ua.danyazero.obsession.api.*;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.dom.*;
            import ua.danyazero.obsession.api.js.*;
            import ua.danyazero.obsession.api.style.*;
            import ua.danyazero.obsession.api.view.*;

            enum Kind { LINE, PIE }
            interface Line extends Widget { }
            @JsModule("acme/charts.js")
            class Charts {
                @JsFunction static native Widget gauge(HTMLElement el);
                @JsFunction(name = "draw") static native Line line(HTMLElement el, Kind kind, List<String> points, int size);
                @JsFunction static native Widget pick(HTMLElement el, IntConsumer onSelect);
                @JsFunction static native Widget label(HTMLElement el, String text);
                @JsFunction static native String title();
                @JsFunction static native void focus(HTMLElement el);
            }
            class Badge implements StaticComponent {
                public StaticView render() { return ua.danyazero.obsession.api.elements.StaticElements.p(Text.of("a")); }
            }
            class T implements ReactiveComponent {
                @State int count;
                @State Integer size;
                @State String text = "";
                List<String> points;
                IntConsumer onSelect;
                T(List<String> points, IntConsumer onSelect) { this.points = points; this.onSelect = onSelect; }
                public ReactiveView render() { return %s; }
                void select(int index) { count = index; }
            }
            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @Test
    void mount_hasTheExportAndTheArgumentsWithoutTheElement() throws Exception {
        var component = lower("div(it -> it.id(\"a\").mount(el -> Charts.line(el, Kind.PIE, points, size)))");

        var element = assertInstanceOf(ElementNode.class, component.view());
        var mount = element.mount();
        assertEquals(new JsExport("acme/charts.js", "draw"), mount.function());
        assertEquals(3, mount.arguments().size());
        assertInstanceOf(EnumConstantExpression.class, mount.arguments().getFirst());
        assertEquals("points", assertInstanceOf(VariableExpression.class, mount.arguments().get(1)).name());
        assertInstanceOf(NonNull.class, mount.arguments().getLast());
        assertNull(mount.widget());
        assertEquals(1, element.attributes().size());
        assertEquals(List.of(new JsExport("acme/charts.js", "draw")), component.functions());
        assertEquals(List.of(), component.widgets());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void mount_staysOnAnElementWithAStyle() throws Exception {
        var element = assertInstanceOf(ElementNode.class, lower("div(it -> it.mount(el -> Charts.gauge(el)).style(s -> s.color(NamedColor.RED)))").view());

        assertEquals(new JsExport("acme/charts.js", "gauge"), element.mount().function());
        assertEquals("class", element.attributes().getFirst().htmlName());
        verifyNoInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = { "index -> count = index", "index -> { count = index; onSelect.accept(count); }", "this::select" })
    void lambdaArgument_isAHandler_andItsBodyIsNotAnInput(String argument) throws Exception {
        var mount = mountOf("div(it -> it.mount(el -> Charts.pick(el, " + argument + ")))");

        assertInstanceOf(HandlerExpression.class, mount.arguments().getFirst());
        assertEquals(Set.of(), mount.reactiveRefs());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void callbackProp_isAnArgument() throws Exception {
        var mount = mountOf("div(it -> it.mount(el -> Charts.pick(el, onSelect)))");

        assertEquals(VariableKind.PROP, assertInstanceOf(VariableExpression.class, mount.arguments().getFirst()).kind());
        verifyNoInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Text.of(\"Loading\")",
            "p(it -> it.id(\"a\").style(s -> s.color(NamedColor.RED)), span(Text.of(\"Loading\")))",
            "Text.of(\"a\"), p()"
    })
    void constantChildren_stay(String children) throws Exception {
        var element = assertInstanceOf(ElementNode.class, lower("div(it -> it.mount(el -> Charts.gauge(el)), " + children + ")").view());

        assertNotNull(element.mount());
        assertFalse(element.children().isEmpty());
        verifyNoInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Text.of(text)",
            "Text.of(count > 0 ? \"a\" : \"b\")",
            "p(Text.of(count))",
            "p(it -> it.id(text))",
            "p(it -> it.onClick(() -> count = 0))",
            "p(it -> it.mount(el -> Charts.gauge(el)))",
            "count > 0 ? p() : null",
            "new Badge()"
    })
    void otherChild_isAnError(String child) throws Exception {
        assertError("div(it -> it.mount(el -> Charts.gauge(el)), p(), " + child + ")", ErrorCode.JS_WIDGET_CHILD);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Charts::gauge",
            "el -> null",
            "el -> { return Charts.gauge(el); }",
            "el -> count > 0 ? Charts.gauge(el) : null",
            "el -> Charts.gauge(null)",
            "el -> made(el)"
    })
    void lambdaThatIsNotOneCallOfAWidgetFunction_isAnError(String widget) throws Exception {
        assertError("div(it -> it.mount(" + widget + ")); } Widget made(HTMLElement el) { return null", ErrorCode.JS_WIDGET_CALL);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "el -> Charts.label(el, el.textContent)                       | JS_WIDGET_ELEMENT",
            "el -> Charts.pick(el, index -> Charts.focus(el))       | JS_WIDGET_ELEMENT",
            "el -> Charts.label(el, text = \"a\")                 | VALUE_WRITE_OUTSIDE_HANDLER",
            "el -> Charts.line(el, Kind.LINE, points, count++)      | VALUE_WRITE_OUTSIDE_HANDLER",
            "el -> Charts.label(el, Charts.title())                 | JS_FUNCTION_OUTSIDE_HANDLER"
    })
    void argumentThatBreaksARule_isAnError(String widget, ErrorCode code) throws Exception {
        assertError("div(it -> it.mount(" + widget + "))", code);
    }

    @Test
    void widgetFunctionInAHandler_isAnError() throws Exception {
        assertError("div(it -> it.onClick(e -> Charts.gauge(e.target)))", ErrorCode.JS_WIDGET_OUTSIDE_MOUNT);
    }

    @Test
    void secondMountOfAnElement_isAnError() throws Exception {
        assertError("div(it -> it.mount(el -> Charts.gauge(el)).mount(el -> Charts.gauge(el)))", ErrorCode.JS_WIDGET_REPEATED);
    }

    private void assertError(String view, ErrorCode code) throws Exception {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);

        lower(view);

        verify(diagnostics).error(any(), eq(code), any(Object[].class));
        verifyNoMoreInteractions(diagnostics);
    }

    private WidgetMount mountOf(String view) throws Exception {
        return assertInstanceOf(ElementNode.class, lower(view).view()).mount();
    }

    private ComponentBlueprint lower(String view) throws Exception {
        var fx = JavacFixture.compile(SOURCE.formatted(view));

        return LoweredUnits.componentOf(new Lowerings(fx.javac, diagnostics).components().lower(fx.elements.getTypeElement("T")));
    }
}
