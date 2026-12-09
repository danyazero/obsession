package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MethodInvocationTree;
import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.BlockExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.LocalDeclaration;
import ua.danyazero.obsession.blueprint.expression.UnaryExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class HandlerLoweringTest {
    private static final String PRELUDE = """
            import ua.danyazero.obsession.api.Event;
            import ua.danyazero.obsession.api.Load;
            import ua.danyazero.obsession.api.action.*;
            import ua.danyazero.obsession.api.dom.HTMLElement;
            import ua.danyazero.obsession.api.dom.HTMLInputElement;
            import ua.danyazero.obsession.api.dom.HTMLButtonElement;

            class T {
                interface Attrs {
                    Attrs onClick(BrowserHandler handler);
                    Attrs onKey(BrowserEventHandler<HTMLElement> handler);
                    <A> Attrs onKey(UnaryHandler<A> handler);
                    Attrs onInput(BrowserEventHandler<HTMLInputElement> handler);
                    <A> Attrs onInput(UnaryHandler<A> handler);
                    <A> Attrs onServer(ServerHandler<A> handler);
                    Attrs onValue(java.util.function.Consumer<String> handler);
                    Attrs plain(String value);
                }

                static Attrs attrs() { return null; }

                int count;
                int other;
            """;

    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @Test
    void lambda_withoutEvent_hasNoParameters() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("() -> count++"));

        assertTrue(handler.parameters().isEmpty());
        assertInstanceOf(UnaryExpression.class, handler.body());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void lambda_withEvent_keepsEventParameter() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onKey", "e -> count++"));

        assertEquals(1, handler.parameters().size());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void lambda_ofAFunctionThatIsNotAServerHandler_keepsItsParameter_asALocalValue() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onValue", "text -> count++"));

        assertEquals(List.of(VariableKind.LOCAL), handler.parameters().stream().map(VariableExpression::kind).toList());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void lambdaParameter_withTheNameOfAField_isReported() throws Exception {
        stubErrors();

        var result = lower("onValue", "other -> count++");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_LOCAL_FIELD_NAME), eq("other"));
    }

    @Test
    void memberReference_localsOfTheMethod_areDeclaredAndRead() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class,
                lower("onClick", "this::add", "void add() { int step = 2; count += step; }"));

        var block = assertInstanceOf(BlockExpression.class, handler.body());
        assertInstanceOf(LocalDeclaration.class, block.statements().getFirst());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void memberReference_parameterKind_matchesLambdaParameterKind() throws Exception {
        var lambda = assertInstanceOf(HandlerExpression.class, lower("onKey", "e -> count++"));
        var reference = assertInstanceOf(HandlerExpression.class,
                lower("onKey", "this::type", "void type(Event<HTMLElement> e) { count++; }"));

        assertEquals(lambda.parameters().getFirst().kind(), reference.parameters().getFirst().kind());
    }

    @Test
    void lambda_blockBody_lowersEveryStatement() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("() -> { count++; other = 1; }"));

        var block = assertInstanceOf(BlockExpression.class, handler.body());
        assertEquals(2, block.statements().size());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void lambda_unsupportedStatement_isReported_andHandlerIsError() throws Exception {
        stubErrors();

        var result = lower("() -> { while (count > 0) { } }");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void lambda_oneBadStatementAmongGood_failsWholeHandler() throws Exception {
        stubErrors();

        var result = lower("() -> { count++; while (count > 0) { } }");

        assertTrue(result.isError());
    }

    @Test
    void lambda_expressionBodyThatFails_isError() throws Exception {
        stubErrors();

        var result = lower("() -> Math.abs(count)");

        assertTrue(result.isError());
    }

    @Test
    void notAFunctionalParameter_fallsBackToValueLowering() throws Exception {
        stubErrors();

        var result = lower("plain", "\"text\"");

        assertFalse(result.isError());
        assertFalse(result instanceof HandlerExpression);
    }

    @Test
    void memberReference_isInlined_withMethodParameters() throws Exception {
        var handler = assertInstanceOf(HandlerExpression.class, lower("onClick", "this::inc", "void inc() { count++; }"));

        assertTrue(handler.parameters().isEmpty());
        var block = assertInstanceOf(BlockExpression.class, handler.body());
        assertEquals(1, block.statements().size());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void memberReference_toForeignMethod_isReported() throws Exception {
        stubErrors();

        var result = lower("onClick", "System.out::println", "");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_HANDLER_REFERENCE_FOREIGN), any(Object[].class));
    }

    @Test
    void memberReference_toNonVoidMethod_isReported() throws Exception {
        stubErrors();

        var result = lower("onClick", "this::get", "int get() { return 1; }");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_HANDLER_METHOD_NOT_VOID), any(Object[].class));
    }

    @Test
    void memberReference_toLoader_isReported() throws Exception {
        stubErrors();

        var result = lower("onClick", "this::fetch", "@Load void fetch() { count++; }");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_HANDLER_METHOD_IS_LOADER), any(Object[].class));
    }

    @Test
    void memberReference_toOverloadedMethod_isReported() throws Exception {
        stubErrors();

        var result = lower("onClick", "this::inc", "void inc() { count++; } void inc(int by) { count += by; }");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_HANDLER_METHOD_OVERLOADED), any(Object[].class));
    }

    @Test
    void serverHandler_isReported_insteadOfThrowing() throws Exception {
        stubErrors();
    
        var result = lower("onServer", "x -> count++");
    
        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_HANDLER_SERVER_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void lambda_whoseParameterIsNotTheEvent_isAServerHandler() throws Exception {
        stubErrors();

        var result = lower("onKey", "(String service) -> count++");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_HANDLER_SERVER_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void referenceToAMethodWhoseParameterIsNotTheEvent_isAServerHandler() throws Exception {
        stubErrors();

        var result = lower("onKey", "this::save", "void save(String service) { count++; }");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_HANDLER_SERVER_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void handlerOfTheEventOfAnotherElement_isNotAServerHandler() throws Exception {
        stubErrors();

        var lambda = lower("onInput", "(Event<HTMLButtonElement> e) -> count++");
        var reference = lower("onInput", "this::type", "void type(Event<HTMLButtonElement> e) { count++; }");

        assertTrue(lambda.isError());
        assertTrue(reference.isError());
        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.STMT_HANDLER_EVENT_OF_ANOTHER_ELEMENT), any(Object[].class));
        verify(diagnostics, never()).error(any(), eq(ErrorCode.STMT_HANDLER_SERVER_UNSUPPORTED), any(Object[].class));
    }

    private Expression lower(String lambda) throws Exception {
        return lower("onClick", lambda, "");
    }

    private Expression lower(String attribute, String argument) throws Exception {
        return lower(attribute, argument, "");
    }

    private Expression lower(String attribute, String argument, String members) throws Exception {
        var fx = JavacFixture.compile(PRELUDE + members + "\n    Object x = attrs()." + attribute + "(" + argument + ");\n}\n");
        var scope = fx.scopeOfInitializer("x");
        var invocation = (MethodInvocationTree) scope.path().getLeaf();

        var literals = new LiteralLowering(fx.javac, diagnostics);
        var values = new ValueLowering(fx.javac, new VariableLowering(fx.javac, literals, new Constructors(fx.javac), diagnostics), literals, diagnostics);
        var statements = new StatementLowering(fx.javac, values, diagnostics);
        var variables = new VariableLowering(fx.javac, literals, new Constructors(fx.javac), diagnostics);
        var handlers = new HandlerLowering(fx.javac, values, variables, statements, diagnostics);

        return handlers.lower(invocation.getArguments().getFirst(), fx.javac.methodOf(scope), scope);
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }
}
