package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.LambdaExpressionTree;
import org.junit.jupiter.api.Test;

import java.util.List;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.ArithmeticResult;
import ua.danyazero.obsession.blueprint.expression.AssignmentExpression;
import ua.danyazero.obsession.blueprint.expression.BlockExpression;
import ua.danyazero.obsession.blueprint.expression.CallbackCall;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.IfStatement;
import ua.danyazero.obsession.blueprint.expression.MemberExpression;
import ua.danyazero.obsession.blueprint.expression.TryStatement;
import ua.danyazero.obsession.blueprint.expression.ReturnStatement;
import ua.danyazero.obsession.blueprint.expression.UnaryExpression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.LocalDeclaration;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.blueprint.VariableKind;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class StatementLoweringTest {
    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @Test
    void block_lowersStatementsInSourceOrder() throws Exception {
        var result = assertInstanceOf(BlockExpression.class, lower("() -> { count = 1; count++; }"));

        assertEquals(2, result.statements().size());
        assertInstanceOf(AssignmentExpression.class, result.statements().getFirst());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void emptyBlock_givesEmptyBlockExpression() throws Exception {
        var result = assertInstanceOf(BlockExpression.class, lower("() -> { }"));

        assertTrue(result.statements().isEmpty());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void expressionBody_isLoweredAsValue() throws Exception {
        assertInstanceOf(AssignmentExpression.class, lower("() -> count = 1"));
        verifyNoInteractions(diagnostics);
    }

    @Test
    void unsupportedStatement_isReported_andBlockIsError() throws Exception {
        stubErrors();

        var result = lower("() -> { count = 1; while (true) { } }");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void everyUnsupportedStatement_isReported() throws Exception {
        stubErrors();

        var result = lower("() -> { while (count > 0) { } do { } while (count > 0); }");

        assertTrue(result.isError());
        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.STMT_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void expressionBodyThatFails_isError() throws Exception {
        stubErrors();

        var result = lower("() -> Math.abs(count)");

        assertTrue(result.isError());
    }

    @Test
    void localWithAValue_isDeclared_withItsTypeAndValue() throws Exception {
        var block = assertInstanceOf(BlockExpression.class, lower("() -> { int step = 2; }"));

        var local = assertInstanceOf(LocalDeclaration.class, block.statements().getFirst());
        assertEquals(new VariableExpression("step", VariableKind.LOCAL, local.variable().position()), local.variable());
        assertEquals("int", local.type());
        assertInstanceOf(LiteralExpression.class, local.value());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void localWithoutAValue_isDeclared_withNoValue() throws Exception {
        var block = assertInstanceOf(BlockExpression.class, lower("() -> { String label; label = \"a\"; }"));

        var local = assertInstanceOf(LocalDeclaration.class, block.statements().getFirst());
        assertEquals("java.lang.String", local.type());
        assertNull(local.value());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void localIsReadAndAssigned_asALocalVariable() throws Exception {
        var block = assertInstanceOf(BlockExpression.class, lower("() -> { int step = 2; step = step + 1; count = step; }"));

        var increment = assertInstanceOf(AssignmentExpression.class, block.statements().get(1));
        var read = assertInstanceOf(AssignmentExpression.class, block.statements().get(2));
        assertEquals(List.of("step", "step"), List.of(
                ((VariableExpression) increment.over()).name(),
                ((VariableExpression) read.expression()).name()));
        assertEquals(VariableKind.LOCAL, ((VariableExpression) read.expression()).kind());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void localWithTheNameOfAField_isReported() throws Exception {
        stubErrors();

        var result = lower("() -> { int other = 1; }");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_LOCAL_FIELD_NAME), eq("other"));
    }

    @Test
    void localWithAValueThatFails_isError() throws Exception {
        stubErrors();

        var result = lower("() -> { int step = Math.abs(count); }");

        assertTrue(result.isError());
    }

    @Test
    void ifWithoutElse_hasNoOtherwise() throws Exception {
        var block = assertInstanceOf(BlockExpression.class, lower("() -> { if (count > 1) { count = 0; } }"));

        var statement = assertInstanceOf(IfStatement.class, block.statements().getFirst());
        assertInstanceOf(BinaryExpression.class, statement.condition());
        var then = assertInstanceOf(BlockExpression.class, statement.then());
        assertInstanceOf(AssignmentExpression.class, then.statements().getFirst());
        assertNull(statement.otherwise());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void ifElse_withoutBlocks_keepsEachStatement() throws Exception {
        var block = assertInstanceOf(BlockExpression.class, lower("() -> { if (count > 1) count = 0; else count++; }"));

        var statement = assertInstanceOf(IfStatement.class, block.statements().getFirst());
        assertInstanceOf(AssignmentExpression.class, statement.then());
        assertInstanceOf(UnaryExpression.class, assertInstanceOf(ArithmeticResult.class, statement.otherwise()).value());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void elseIf_isAnIfInTheOtherwise() throws Exception {
        var block = assertInstanceOf(BlockExpression.class,
                lower("() -> { if (count > 1) { count = 0; } else if (count < 0) { count = 1; } else { count++; } }"));

        var statement = assertInstanceOf(IfStatement.class, block.statements().getFirst());
        var nested = assertInstanceOf(IfStatement.class, statement.otherwise());
        assertInstanceOf(BlockExpression.class, nested.otherwise());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void conditionReadsALocal() throws Exception {
        var block = assertInstanceOf(BlockExpression.class, lower("() -> { boolean big = count > 1; if (big) count = 0; }"));

        var statement = assertInstanceOf(IfStatement.class, block.statements().get(1));
        assertEquals(new VariableExpression("big", VariableKind.LOCAL, statement.condition().position()), statement.condition());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void returnInABranch_isAReturnStatement() throws Exception {
        var block = assertInstanceOf(BlockExpression.class, lower("() -> { if (count > 1) return; count++; }"));

        var statement = assertInstanceOf(IfStatement.class, block.statements().getFirst());
        assertInstanceOf(ReturnStatement.class, statement.then());
        assertInstanceOf(UnaryExpression.class, assertInstanceOf(ArithmeticResult.class, block.statements().get(1)).value());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void returnAtTheEnd_isAReturnStatement() throws Exception {
        var block = assertInstanceOf(BlockExpression.class, lower("() -> { count++; return; }"));

        assertInstanceOf(ReturnStatement.class, block.statements().get(1));
        verifyNoInteractions(diagnostics);
    }

    @Test
    void ifWithAFailedBranch_isError() throws Exception {
        stubErrors();

        assertTrue(lower("() -> { if (count > 1) { count = 0; } else { while (count > 0) { } } }").isError());
        assertTrue(lower("() -> { if (count > 1) { while (count > 0) { } } }").isError());
        assertTrue(lower("() -> { if (Math.abs(count) > 1) count = 0; }").isError());
    }

    @Test
    void tryCatch_keepsTheBodyAndTheClause() throws Exception {
        var block = assertInstanceOf(BlockExpression.class,
                lower("() -> { try { count++; } catch (IllegalStateException failure) { count = 0; } }"));

        var attempt = assertInstanceOf(TryStatement.class, block.statements().getFirst());
        assertInstanceOf(UnaryExpression.class, assertInstanceOf(ArithmeticResult.class, attempt.body().statements().getFirst()).value());
        var clause = attempt.catches().getFirst();
        assertEquals(List.of("java.lang.IllegalStateException"), clause.types());
        assertEquals("failure", clause.variable().name());
        assertEquals(VariableKind.LOCAL, clause.variable().kind());
        assertInstanceOf(AssignmentExpression.class, clause.body().statements().getFirst());
        assertNull(attempt.finallyBlock());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void multiCatch_keepsEveryTypeInTheOrderOfTheSource() throws Exception {
        var block = assertInstanceOf(BlockExpression.class,
                lower("() -> { try { count++; } catch (IllegalStateException | IllegalArgumentException failure) { } }"));

        var attempt = assertInstanceOf(TryStatement.class, block.statements().getFirst());
        assertEquals(List.of("java.lang.IllegalStateException", "java.lang.IllegalArgumentException"),
                attempt.catches().getFirst().types());
    }

    @Test
    void caughtType_isTheBinaryName() throws Exception {
        var block = assertInstanceOf(BlockExpression.class,
                lower("() -> { try { count++; } catch (Invalid failure) { } catch (RuntimeException failure) { } }"));

        var attempt = assertInstanceOf(TryStatement.class, block.statements().getFirst());
        assertEquals(List.of(List.of("T$Invalid"), List.of("java.lang.RuntimeException")),
                attempt.catches().stream().map(it -> it.types()).toList());
    }

    @Test
    void tryFinally_withoutACatch_keepsTheFinallyBlock() throws Exception {
        var block = assertInstanceOf(BlockExpression.class, lower("() -> { try { count++; } finally { other = 0; } }"));

        var attempt = assertInstanceOf(TryStatement.class, block.statements().getFirst());
        assertTrue(attempt.catches().isEmpty());
        assertInstanceOf(AssignmentExpression.class, attempt.finallyBlock().statements().getFirst());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void messageAndDetails_ofTheParameter_areFieldsOfTheError() throws Exception {
        var block = assertInstanceOf(BlockExpression.class, lower(
                "() -> { try { count++; } catch (Invalid failure) { text = failure.getMessage(); text = failure.details(); } }"));

        var clause = assertInstanceOf(TryStatement.class, block.statements().getFirst()).catches().getFirst();
        var members = clause.body().statements().stream()
                .map(it -> assertInstanceOf(MemberExpression.class, ((AssignmentExpression) it).expression()))
                .toList();
        assertEquals(List.of("message", "details"), members.stream().map(MemberExpression::member).toList());
        assertEquals(clause.variable().name(), ((VariableExpression) members.getFirst().of()).name());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void otherUseOfTheParameter_isReported() throws Exception {
        stubErrors();

        assertTrue(lower("() -> { try { } catch (Invalid failure) { text = failure.toString(); } }").isError());
        assertTrue(lower("() -> { try { } catch (Invalid failure) { failure = null; } }").isError());
        assertTrue(lower("() -> { try { } catch (Invalid failure) { boolean same = failure == null; } }").isError());
        verify(diagnostics, times(3)).error(any(), eq(ErrorCode.STMT_CATCH_PARAMETER_USE), eq("failure"));
    }

    @Test
    void details_ofAnExceptionWithoutErrorDetails_isReported() throws Exception {
        stubErrors();

        var result = lower("() -> { try { } catch (Plain failure) { text = failure.details(); } }");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_CATCH_PARAMETER_USE), eq("failure"));
    }

    @Test
    void tryWithResources_isReported() throws Exception {
        stubErrors();

        var result = lower("() -> { try (java.io.StringReader reader = new java.io.StringReader(\"\")) { count++; } }");

        assertTrue(result.isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_UNSUPPORTED), eq("a try with resources"));
    }

    @Test
    void tryWithAFailedPart_isError() throws Exception {
        stubErrors();

        assertTrue(lower("() -> { try { while (count > 0) { } } finally { } }").isError());
        assertTrue(lower("() -> { try { } catch (Invalid failure) { while (count > 0) { } } }").isError());
        assertTrue(lower("() -> { try { } finally { while (count > 0) { } } }").isError());
        assertTrue(lower("() -> { try { } catch (Invalid other) { } }").isError());
    }

    @Test
    void helperCall_isTheBodyOfTheMethod_calledWithTheArguments() throws Exception {
        var block = assertInstanceOf(BlockExpression.class, lower("() -> { add(2); this.add(3); }"));

        for (var statement : block.statements()) {
            var call = assertInstanceOf(CallbackCall.class, statement);
            var helper = assertInstanceOf(HandlerExpression.class, call.callback());
            assertEquals(List.of("by"), helper.parameters().stream().map(VariableExpression::name).toList());
            assertEquals(VariableKind.LOCAL, helper.parameters().getFirst().kind());
            assertInstanceOf(AssignmentExpression.class, ((BlockExpression) helper.body()).statements().getFirst());
            assertInstanceOf(LiteralExpression.class, call.arguments().getFirst());
        }
        verifyNoInteractions(diagnostics);
    }

    @Test
    void helperThatCallsAHelper_isInlinedInside_andKeepsItsReturn() throws Exception {
        var reset = (HandlerExpression) assertInstanceOf(CallbackCall.class, lower("() -> reset()")).callback();
        var statements = ((BlockExpression) reset.body()).statements();
        assertInstanceOf(HandlerExpression.class, assertInstanceOf(CallbackCall.class, statements.getFirst()).callback());
        assertInstanceOf(ReturnStatement.class, assertInstanceOf(IfStatement.class, statements.get(1)).then());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void helperThatCallsItself_isReported() throws Exception {
        stubErrors();

        assertTrue(lower("() -> { loop(); }").isError());
        assertTrue(lower("() -> { ping(); }").isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_HELPER_RECURSION), eq("loop"));
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_HELPER_RECURSION), eq("ping"));
    }

    @Test
    void helperThatReturnsAValue_isInlinedAsAValue_andReturnsIt() throws Exception {
        var block = assertInstanceOf(BlockExpression.class, lower("() -> { int sum = total() + 1; other = this.total(); total(); }"));

        var local = assertInstanceOf(LocalDeclaration.class, block.statements().get(0));
        var call = assertInstanceOf(CallbackCall.class, assertInstanceOf(BinaryExpression.class, assertInstanceOf(ArithmeticResult.class, local.value()).value()).left());
        var total = assertInstanceOf(HandlerExpression.class, call.callback());
        var returned = assertInstanceOf(ReturnStatement.class, ((BlockExpression) total.body()).statements().getFirst());
        assertInstanceOf(VariableExpression.class, returned.value());
        var assignment = assertInstanceOf(AssignmentExpression.class, block.statements().get(1));
        assertInstanceOf(HandlerExpression.class, assertInstanceOf(CallbackCall.class, assignment.expression()).callback());
        assertInstanceOf(HandlerExpression.class, assertInstanceOf(CallbackCall.class, block.statements().get(2)).callback());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void callOfALoader_inAHandlerOrOutside_isReported() throws Exception {
        stubErrors();

        assertTrue(lower("() -> { load(); }").isError());
        assertTrue(lower("() -> this.load()", false).isError());
        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.VALUE_LOADER_CALLED), eq("load"));
    }

    @Test
    void returnWithoutAValue_hasNoValue() throws Exception {
        var block = assertInstanceOf(BlockExpression.class, lower("() -> { count++; return; }"));

        assertNull(assertInstanceOf(ReturnStatement.class, block.statements().get(1)).value());
    }

    @Test
    void helperCallOutsideAHandler_isReported() throws Exception {
        stubErrors();

        assertTrue(lower("() -> reset()", false).isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_HELPER_CALL_OUTSIDE_HANDLER), eq("reset"));
    }

    @Test
    void helperWithAFailedStatement_isError() throws Exception {
        stubErrors();

        assertTrue(lower("() -> { broken(); }").isError());
        verify(diagnostics).error(any(), eq(ErrorCode.STMT_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void staticMethod_isNotAHelper() throws Exception {
        stubErrors();

        assertTrue(lower("() -> { nothing(); }").isError());
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_UNSUPPORTED), any(Object[].class));
    }

    private Expression lower(String lambdaSource) throws Exception {
        return lower(lambdaSource, true);
    }

    private Expression lower(String lambdaSource, boolean inHandler) throws Exception {
        var fx = JavacFixture.compile("""
                class T {
                    static class Invalid extends RuntimeException implements ua.danyazero.obsession.api.action.ErrorDetails<String> {
                        public String details() { return ""; }
                    }
                    static class Plain extends RuntimeException {
                        public String details() { return ""; }
                    }

                    int count;
                    int other;
                    String text;

                    void add(int by) { count += by; }
                    void reset() { add(-count); if (count > 0) return; other = 0; }
                    void loop() { loop(); }
                    void ping() { pong(); }
                    void pong() { ping(); }
                    int total() { return count; }
                    @ua.danyazero.obsession.api.Load void load() { count = 0; }
                    void broken() { while (count > 0) { } }
                    static void nothing() { }

                    Runnable x = %s;
                }
                """.formatted(lambdaSource));
        var initializer = fx.scopeOfInitializer("x");
        var scope = inHandler ? initializer.insideHandler(java.util.Set.of()) : initializer;
        var lambda = (LambdaExpressionTree) scope.path().getLeaf();

        var literals = new LiteralLowering(fx.javac, diagnostics);
        var constructors = new Constructors(fx.javac);
        var values = new ValueLowering(fx.javac, new VariableLowering(fx.javac, literals, constructors, diagnostics), literals, diagnostics);

        return new StatementLowering(fx.javac, values, diagnostics).lower(lambda.getBody(), scope);
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }
}
