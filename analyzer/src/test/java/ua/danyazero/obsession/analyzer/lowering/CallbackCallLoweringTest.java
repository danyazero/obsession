package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MethodInvocationTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Owner;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.*;

public class CallbackCallLoweringTest {

    private static final String HEADER = """
            import java.util.function.*;
            import ua.danyazero.obsession.api.State;
            import ua.danyazero.obsession.api.action.*;
            class T {
                interface Attrs { Attrs onClick(BrowserHandler handler); }
                static Attrs attrs() { return null; }

                @State int count;
                Runnable onPress;
                IntConsumer onChange;
                Supplier<String> label;
                Runnable plain;
                Supplier<String> source;

                T(Runnable onPress, IntConsumer onChange, Supplier<String> label) {
                    this.onPress = onPress;
                    this.onChange = onChange;
                    this.label = label;
                }
            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    static List<Arguments> callArguments = List.of(
            argumentSet("without arguments", "() -> onPress.run()", "onPress", 0),
            argumentSet("with an argument", "() -> onChange.accept(count + 1)", "onChange", 1),
            argumentSet("that returns a value", "() -> label.get()", "label", 0),
            argumentSet("through this", "() -> this.onPress.run()", "onPress", 0)
    );

    @ParameterizedTest
    @FieldSource("callArguments")
    void callOfACallbackProp_becomesACallbackCall(String handler, String callback, int arguments) throws Exception {
        var lowered = assertInstanceOf(HandlerExpression.class, lower(handler));
        var call = assertInstanceOf(CallbackCall.class, lowered.body());

        assertEquals(new VariableExpression(callback, VariableKind.PROP, call.callback().position()), call.callback());
        assertEquals(arguments, call.arguments().size());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void argumentsOfTheCall_areLoweredAsValues() throws Exception {
        var call = (CallbackCall) ((HandlerExpression) lower("() -> onChange.accept(count + 1)")).body();

        var sum = assertInstanceOf(BinaryExpression.class, assertInstanceOf(ArithmeticResult.class, call.arguments().getFirst()).value());
        assertEquals(VariableKind.STATE, assertInstanceOf(VariableExpression.class, sum.left()).kind());
    }

    static List<Arguments> unsupportedArguments = List.of(
            argumentSet("call that returns a value, of a field that is not a prop", "() -> source.get()"),
            argumentSet("call of a field that is not a prop", "() -> plain.run()")
    );

    @ParameterizedTest
    @FieldSource("unsupportedArguments")
    void otherCall_isUnsupported(String handler) throws Exception {
        stubErrors();

        assertTrue(lower(handler).isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void callOutsideAHandler_isReported() throws Exception {
        stubErrors();
        var fx = JavacFixture.compile(HEADER + "    void x() { onPress.run(); }\n}\n");
        var scope = reactive(fx.scopeOfCall("run"));

        assertSame(Expression.ERROR, values(fx).lower(scope.path().getLeaf(), scope));
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_CALLBACK_CALL_OUTSIDE_HANDLER), any(Object[].class));
    }

    private Expression lower(String handler) throws Exception {
        var fx = JavacFixture.compile(HEADER + "    Object x = attrs().onClick(" + handler + ");\n}\n");
        var scope = reactive(fx.scopeOfInitializer("x"));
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

    private static Scope reactive(Scope scope) {
        return new Scope(new Owner("T", true), scope.path());
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }
}
