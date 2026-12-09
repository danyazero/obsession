package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.LambdaExpressionTree;
import org.junit.jupiter.api.Test;

import java.util.List;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.AssignmentExpression;
import ua.danyazero.obsession.blueprint.expression.BlockExpression;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.IfStatement;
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
        var block = assertInstanceOf(BlockExpression.class, lower("() -> { String text; text = \"a\"; }"));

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
        assertInstanceOf(UnaryExpression.class, statement.otherwise());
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
        assertInstanceOf(UnaryExpression.class, block.statements().get(1));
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

    private Expression lower(String lambdaSource) throws Exception {
        var fx = JavacFixture.compile("""
                class T {
                    int count;
                    int other;
                    Runnable x = %s;
                }
                """.formatted(lambdaSource));
        var scope = fx.scopeOfInitializer("x").insideHandler();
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
