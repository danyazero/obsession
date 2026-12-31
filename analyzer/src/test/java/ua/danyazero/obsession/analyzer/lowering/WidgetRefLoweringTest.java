package ua.danyazero.obsession.analyzer.lowering;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import ua.danyazero.obsession.analyzer.Lowerings;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class WidgetRefLoweringTest {

    private static final String SOURCE = """
            import static ua.danyazero.obsession.api.elements.ReactiveElements.*;
            import java.util.*;
            import java.util.function.*;
            import ua.danyazero.obsession.api.*;
            import ua.danyazero.obsession.api.component.*;
            import ua.danyazero.obsession.api.dom.*;
            import ua.danyazero.obsession.api.js.*;
            import ua.danyazero.obsession.api.list.*;
            import ua.danyazero.obsession.api.view.*;

            interface Titled<V> { void title(V value); }
            interface Line extends Widget, Titled<Consumer<String>> {
                String imageUri();
                Integer size();
                void reset();
                void zoom(double factor, Integer step);
                void onPick(IntConsumer pick);
                static void help() { }
            }
            interface Broken extends Widget { void destroy(); default void own() { } void all(String... names); }
            @JsModule("acme/charts.js")
            class Charts {
                @JsFunction static native Line line(HTMLElement el);
                @JsFunction static native Broken broken(HTMLElement el);
            }
            interface Images { void save(String uri); int limit(); boolean has(Object value); }
            class Child implements ReactiveComponent {
                final Object chart;
                Child(Object chart) { this.chart = chart; }
                public ReactiveView render() { return div(); }
            }
            class T implements ReactiveComponent {
                @State int count;
                @State String image = "";
                @State ReactiveList<String> names = ReactiveList.of();
                %s
            }
            """;
    private static final String FIELD = "final WidgetRef<Line> chart = new WidgetRef<>();";
    private static final String MOUNT = "div(it -> it.mount(chart, el -> Charts.line(el)))";

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @Test
    void mount_keepsTheNameOfTheField_andTheComponentHasIt() throws Exception {
        var component = lower(FIELD + render(MOUNT));

        assertEquals("chart", assertInstanceOf(ElementNode.class, component.view()).mount().widget());
        assertEquals(List.of("chart"), component.widgets());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void severalFields_haveTheOrderOfTheDeclaration() throws Exception {
        var component = lower("private final WidgetRef<Line> b = new WidgetRef<>(); final WidgetRef<Line> a = new WidgetRef<Line>();"
                              + render("div(div(it -> it.mount(this.a, el -> Charts.line(el))), div(it -> it.mount(b, el -> Charts.line(el))))"));

        assertEquals(List.of("b", "a"), component.widgets());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void callOfAMethod_checksTheWidget_andLowersTheArgumentsAsOfAFunction() throws Exception {
        var call = assertInstanceOf(WidgetCall.class, handler("chart.get().zoom(count, count)"));

        assertEquals("chart", assertInstanceOf(WidgetRead.class, assertInstanceOf(NonNull.class, call.widget()).value()).widget());
        assertEquals("zoom", call.method());
        assertEquals(2, call.arguments().size());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void resultOfAMethod_isAValue() throws Exception {
        var assignment = assertInstanceOf(AssignmentExpression.class, handler("image = this.chart.get().imageUri()"));

        assertEquals("imageUri", assertInstanceOf(WidgetCall.class, assignment.expression()).method());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void boxedResult_isCheckedWhereAPrimitiveIsNecessary() throws Exception {
        var assignment = assertInstanceOf(AssignmentExpression.class, handler("count = chart.get().size()"));

        assertInstanceOf(WidgetCall.class, assertInstanceOf(NonNull.class, assignment.expression()).value());
        verifyNoInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = { "chart.get().onPick(index -> count = index)", "chart.get().title(text -> image = text)" })
    void lambdaArgument_isAHandler_alsoThroughATypeVariable(String call) throws Exception {
        var widget = assertInstanceOf(WidgetCall.class, handler(call));

        assertInstanceOf(HandlerExpression.class, widget.arguments().getFirst());
        verifyNoInteractions(diagnostics);
    }

    @ParameterizedTest
    @CsvSource({ "chart.get() != null,NOT_EQUAL", "null == chart.get(),EQUAL" })
    void comparisonWithNull_readsTheWidgetWithoutACheck(String condition, BinaryOperator operator) throws Exception {
        var assignment = assertInstanceOf(AssignmentExpression.class, handler("count = " + condition + " ? 1 : 0"));

        var comparison = assertInstanceOf(BinaryExpression.class, assertInstanceOf(ConditionExpression.class, assignment.expression()).condition());
        assertEquals(operator, comparison.kind());
        assertTrue(comparison.left() instanceof WidgetRead || comparison.right() instanceof WidgetRead);
        verifyNoInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "() -> { if (chart.get() != null) { chart.get().reset(); } }",
            "this::export",
            "() -> export()",
            "(Images images) -> { var uri = chart.get().imageUri(); images.save(uri); }",
            "(Images images) -> chart.get().zoom(1.5, images.limit())"
    })
    void widget_canBeUsedInTheBrowserPartOfAHandler(String handler) throws Exception {
        lower(FIELD + render("div(" + MOUNT + ", button(it -> it.onClick(" + handler + ")))") + " void export() { image = chart.get().imageUri(); }");

        verifyNoInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "WidgetRef<Line> chart = new WidgetRef<>();",
            "final WidgetRef<Line> chart = null;",
            "final WidgetRef<Line> chart; T(WidgetRef<Line> chart) { this.chart = chart; }",
            "@State final WidgetRef<Line> chart = new WidgetRef<>();"
    })
    void otherDeclarationOfTheField_isAnError(String field) throws Exception {
        assertError(field + render(MOUNT), ErrorCode.JS_WIDGET_REF_FIELD);
    }

    @Test
    void staticField_isAnError() throws Exception {
        assertError("static final WidgetRef<Line> chart = new WidgetRef<>();" + render("div()"), ErrorCode.JS_WIDGET_REF_FIELD);
    }

    @Test
    void fieldWithoutAMount_isAnError() throws Exception {
        assertError(FIELD + render("div(it -> it.onClick(() -> chart.get().reset()))"), ErrorCode.JS_WIDGET_REF_NOT_MOUNTED);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "div(@, @)                                                     | JS_WIDGET_REF_REPEATED",
            "count > 0 ? @ : @                                             | JS_WIDGET_REF_REPEATED",
            "ul(names.each(name -> li(@)))                                 | JS_WIDGET_REF_IN_LIST",
            "div(@, new Child(chart))                                      | JS_WIDGET_REF_AS_VALUE",
            "div(@, div(it -> it.mount(null, el -> Charts.line(el))))      | JS_WIDGET_REF_AS_VALUE",
            "div(@, Text.of(chart.get().imageUri()))                       | JS_WIDGET_REF_OUTSIDE_HANDLER",
            "div(@, chart.get() == null ? p() : null)                      | JS_WIDGET_REF_OUTSIDE_HANDLER"
    })
    void useInTheViewThatBreaksARule_isAnError(String view, ErrorCode code) throws Exception {
        assertError(FIELD + render(view.replace("@", MOUNT)), code);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "() -> { var line = chart.get(); }                             | JS_WIDGET_REF_READ",
            "() -> { chart.get(); }                                        | JS_WIDGET_REF_READ",
            "() -> image = \"\" + chart.get()                              | JS_WIDGET_REF_READ",
            "() -> (count > 0 ? chart.get() : null).reset()                | JS_WIDGET_REF_READ",
            "() -> { var ref = chart; }                                    | JS_WIDGET_REF_AS_VALUE",
            "() -> { if (this.chart == null) { count = 1; } }              | JS_WIDGET_REF_AS_VALUE",
            "() -> image = chart.get().toString()                          | VALUE_UNSUPPORTED",
            "() -> chart.get().zoom(1, null)                               | ",
            "(Images images) -> images.save(chart.get().imageUri())        | STMT_RUN_WIDGET",
            "(Images images) -> images.save(this.chart.get().imageUri())   | STMT_RUN_WIDGET",
            "(Images images) -> chart.get().onPick(index -> images.save(image)) | JS_FUNCTION_CALLBACK_DEPENDENCY"
    })
    void useInAHandlerThatBreaksARule_isAnError(String handler, ErrorCode code) throws Exception {
        var component = FIELD + render("div(" + MOUNT + ", button(it -> it.onClick(" + handler + ")))");
        if (code != null) {
            assertError(component, code);
        } else {
            lower(component);
            verifyNoInteractions(diagnostics);
        }
    }

    @Test
    void comparisonOfTwoWidgets_isAnError_forEach() throws Exception {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);

        lower(FIELD + render("div(it -> it.mount(chart, el -> Charts.line(el)).onClick(() -> count = chart.get() == chart.get() ? 1 : 0))"));

        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.JS_WIDGET_REF_READ), any(Object[].class));
        verifyNoMoreInteractions(diagnostics);
    }

    @Test
    void useInALoader_isAnError() throws Exception {
        assertError(FIELD + render(MOUNT) + " @Load void load() { image = chart.get().imageUri(); }", ErrorCode.JS_WIDGET_REF_OUTSIDE_HANDLER);
    }

    @Test
    void useInTheFirstValueOfState_isAnError() throws Exception {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);

        lower(FIELD + "@State String uri = chart.get().imageUri();" + render("div(" + MOUNT + ", Text.of(uri))"));

        verify(diagnostics).error(any(), eq(ErrorCode.COMPONENT_STATE_INIT_READS_FIELD), any(Object[].class));
    }

    @ParameterizedTest
    @ValueSource(strings = { "destroy()", "own()", "all(\"a\", \"b\")" })
    void methodThatTheInterfaceCannotHave_isNotLowered_becauseItsDeclarationHasTheError(String call) throws Exception {
        var component = lower("final WidgetRef<Broken> chart = new WidgetRef<>();"
                              + render("div(it -> it.mount(chart, el -> Charts.broken(el)).onClick(() -> chart.get()." + call + "))"));

        assertEquals(List.of(), assertInstanceOf(ElementNode.class, component.view()).events());
        verifyNoInteractions(diagnostics);
    }

    private void assertError(String members, ErrorCode code) throws Exception {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);

        lower(members);

        verify(diagnostics).error(any(), eq(code), any(Object[].class));
        verifyNoMoreInteractions(diagnostics);
    }

    private Expression handler(String body) throws Exception {
        var component = lower(FIELD + render("div(it -> it.mount(chart, el -> Charts.line(el)).onClick(() -> { " + body + "; }))"));
        var handler = assertInstanceOf(HandlerExpression.class, assertInstanceOf(ElementNode.class, component.view()).events().getFirst().handler());

        return assertInstanceOf(BlockExpression.class, handler.body()).statements().getFirst();
    }

    private static String render(String view) {
        return " public ReactiveView render() { return " + view + "; }";
    }

    private ComponentBlueprint lower(String members) throws Exception {
        var fx = JavacFixture.compile(SOURCE.formatted(members));

        return LoweredUnits.componentOf(new Lowerings(fx.javac, diagnostics).components().lower(fx.elements.getTypeElement("T")));
    }
}
