package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MethodInvocationTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Owner;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.JsExport;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

public class JsCallLoweringTest {

    private static final String HEADER = """
            import java.util.function.*;
            import ua.danyazero.obsession.api.*;
            import ua.danyazero.obsession.api.action.*;
            import ua.danyazero.obsession.api.dom.*;
            import ua.danyazero.obsession.api.js.*;
            @JsModule("acme/charts.js")
            class Charts {
                @JsFunction static native void draw(HTMLElement el, String title, int height);
                @JsFunction(name = "readTitle") static native String title();
                @JsFunction static native Integer height();
                @JsFunction static native void scale(float factor);
                static native void other();
                @JsFunction static native void watch(String name, IntConsumer onSelect);
                @JsFunction static native int pick(IntPredicate filter);
                @JsFunction static native void later(Runnable task);
                @JsFunction(server = Side.JAVA) public static boolean valid(String text, int limit) { return true; }
            }
            @JsModule("charts.js")
            class Wrong {
                @JsFunction static native void draw();
            }
            class T {
                interface Attrs { Attrs onClick(BrowserEventHandler<HTMLElement> handler); }
                static Attrs attrs() { return null; }

                @State int count;
                @State Integer size;
                @State String text;
                IntConsumer onSelect;
                T(IntConsumer onSelect) { this.onSelect = onSelect; }

                void select(int index) { count = index; }
                void tick() { Charts.later(this::tick); }
                void first() { Charts.later(() -> second()); }
                void second() { Charts.later(this::first); }
            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);
    private final Owner owner = new Owner("T", true);

    @Test
    void call_hasTheExportAndTheArguments() throws Exception {
        var call = assertInstanceOf(ClientCall.class, bodyOf("e -> Charts.draw(e.target, text, count)"));

        assertEquals(new JsExport("acme/charts.js", "draw"), call.function());
        assertEquals(3, call.arguments().size());
        var element = assertInstanceOf(MemberExpression.class, call.arguments().getFirst());
        assertEquals("target", element.member());
        assertEquals(VariableKind.EVENT, assertInstanceOf(VariableExpression.class, element.of()).kind());
        assertEquals(VariableKind.STATE, assertInstanceOf(VariableExpression.class, call.arguments().get(1)).kind());
        assertEquals(List.of(new JsExport("acme/charts.js", "draw")), owner.functions());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void nameOfTheAnnotation_isTheNameOfTheExport_andTheResultIsAValue() throws Exception {
        var assignment = assertInstanceOf(AssignmentExpression.class, bodyOf("e -> text = Charts.title()"));

        assertEquals(new JsExport("acme/charts.js", "readTitle"), assertInstanceOf(ClientCall.class, assignment.expression()).function());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void boxedArgumentAndResult_areCheckedForNull_whereJavaUnboxesThem() throws Exception {
        var call = assertInstanceOf(ClientCall.class, bodyOf("e -> Charts.draw(e.target, text, size)"));
        assertInstanceOf(NonNull.class, call.arguments().getLast());

        var assignment = assertInstanceOf(AssignmentExpression.class, bodyOf("e -> count = Charts.height()"));
        assertInstanceOf(ClientCall.class, assertInstanceOf(NonNull.class, assignment.expression()).value());

        var same = assertInstanceOf(AssignmentExpression.class, bodyOf("e -> size = Charts.height()"));
        assertInstanceOf(ClientCall.class, same.expression());
        verifyNoInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = { "index -> count = index", "(index -> { count = index; })", "this::select" })
    void functionArgument_isAHandler(String argument) throws Exception {
        var call = assertInstanceOf(ClientCall.class, bodyOf("e -> Charts.watch(text, " + argument + ")"));

        var handler = assertInstanceOf(HandlerExpression.class, call.arguments().getLast());
        assertEquals(List.of("index"), handler.parameters().stream().map(VariableExpression::name).toList());
        assertEquals(VariableKind.LOCAL, handler.parameters().getFirst().kind());
        assertEquals("java.util.function.IntConsumer", assertInstanceOf(TypeRef.Declared.class, handler.type()).qualifiedName());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void callbackProp_andAReferenceToIt_andNull_areArguments() throws Exception {
        var call = assertInstanceOf(ClientCall.class, bodyOf("e -> Charts.watch(text, onSelect)"));
        assertEquals(VariableKind.PROP, assertInstanceOf(VariableExpression.class, call.arguments().getLast()).kind());

        var reference = assertInstanceOf(ClientCall.class, bodyOf("e -> Charts.watch(text, onSelect::accept)"));
        assertInstanceOf(CallbackReference.class, reference.arguments().getLast());

        var none = assertInstanceOf(ClientCall.class, bodyOf("e -> Charts.watch(text, count > 0 ? onSelect : null)"));
        assertInstanceOf(ConditionExpression.class, none.arguments().getLast());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void functionArgumentThatGivesAValue_returnsIt() throws Exception {
        var assignment = assertInstanceOf(AssignmentExpression.class, bodyOf("e -> count = Charts.pick(index -> index > count)"));
        var call = assertInstanceOf(ClientCall.class, assignment.expression());

        assertInstanceOf(ReturnStatement.class, assertInstanceOf(HandlerExpression.class, call.arguments().getFirst()).body());
        verifyNoInteractions(diagnostics);
    }

    @ParameterizedTest
    @CsvSource({ "this::tick, tick", "() -> tick(), tick", "this::first, first", "() -> second(), second" })
    void methodThatGivesItselfToAFunction_isACycle(String argument, String method) throws Exception {
        stubErrors();

        assertTrue(lower("e -> Charts.later(" + argument + ")").isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_HELPER_RECURSION), argThat((Object name) -> name.toString().equals(method)));
    }

    @Test
    void intArgumentOfAFloatParameter_isConverted() throws Exception {
        var call = assertInstanceOf(ClientCall.class, bodyOf("e -> Charts.scale(count)"));

        assertInstanceOf(NumericCast.class, call.arguments().getFirst());
    }

    @Test
    void functionThatIsCalledTwoTimes_isInTheListOneTime() throws Exception {
        bodyOf("e -> { Charts.title(); Charts.height(); Charts.title(); }");

        assertEquals(List.of(new JsExport("acme/charts.js", "readTitle"), new JsExport("acme/charts.js", "height")), owner.functions());
    }

    @Test
    void callOutsideAHandler_isReported() throws Exception {
        stubErrors();
        var fx = JavacFixture.compile(HEADER + "    String x = Charts.title();\n}\n");
        var scope = new Scope(owner, fx.scopeOfInitializer("x").path());

        assertSame(Expression.ERROR, values(fx).lower(scope.path().getLeaf(), scope));
        verify(diagnostics).error(any(), eq(ErrorCode.JS_FUNCTION_OUTSIDE_HANDLER), eq("Charts.title"));
        assertEquals(List.of(), owner.functions());
    }

    @Test
    void isomorphicFunction_isAValueInAndOutsideAHandler() throws Exception {
        var inside = assertInstanceOf(ClientCall.class, bodyOf("e -> Charts.draw(e.target, Charts.valid(text, 3) ? text : \"\", 1)"));
        assertInstanceOf(IsomorphicCall.class, assertInstanceOf(ConditionExpression.class, inside.arguments().get(1)).condition());

        var fx = JavacFixture.compile(HEADER + "    boolean x = Charts.valid(text, size);\n}\n");
        var scope = new Scope(owner, fx.scopeOfInitializer("x").path());
        var call = assertInstanceOf(IsomorphicCall.class, values(fx).lower(scope.path().getLeaf(), scope));

        assertEquals(new JsExport("acme/charts.js", "valid"), call.function());
        assertEquals("Charts", call.owner());
        assertEquals("valid", call.method());
        assertInstanceOf(NonNull.class, call.arguments().getLast());
        assertEquals(Set.of("state:text", "state:size"), call.reactiveRefs());
        assertEquals(List.of(new JsExport("acme/charts.js", "valid"), new JsExport("acme/charts.js", "draw")), owner.functions());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void nativeMethodWithoutTheAnnotation_isUnsupported() throws Exception {
        stubErrors();

        assertTrue(lower("e -> Charts.other()").isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void functionWhoseDeclarationIsReported_hasNoSecondError() throws Exception {
        assertTrue(lower("e -> Wrong.draw()").isError());

        verifyNoInteractions(diagnostics);
        assertEquals(List.of(), owner.functions());
    }

    private Expression bodyOf(String handler) throws Exception {
        return assertInstanceOf(HandlerExpression.class, lower(handler)).body();
    }

    private Expression lower(String handler) throws Exception {
        var fx = JavacFixture.compile(HEADER + "    Object x = attrs().onClick(" + handler + ");\n}\n");
        var scope = new Scope(owner, fx.scopeOfInitializer("x").path());
        var invocation = assertInstanceOf(MethodInvocationTree.class, scope.path().getLeaf());

        var values = values(fx);
        var variables = new VariableLowering(fx.javac, new LiteralLowering(fx.javac, diagnostics), new Constructors(fx.javac), diagnostics);
        var handlers = new HandlerLowering(fx.javac, values, variables, new StatementLowering(fx.javac, values, diagnostics), diagnostics);

        return handlers.lowerEvent(invocation.getArguments().getFirst(), fx.javac.methodOf(scope).getParameters().getFirst().asType(), scope);
    }

    private ValueLowering values(JavacFixture fx) {
        var literals = new LiteralLowering(fx.javac, diagnostics);

        return new ValueLowering(fx.javac, new VariableLowering(fx.javac, literals, new Constructors(fx.javac), diagnostics), literals, diagnostics);
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }
}
