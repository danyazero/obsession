package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.LambdaExpressionTree;
import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.AssignmentExpression;
import ua.danyazero.obsession.blueprint.expression.BlockExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;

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

        var result = lower("() -> { return; return; }");

        assertTrue(result.isError());
        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.STMT_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void expressionBodyThatFails_isError() throws Exception {
        stubErrors();

        var result = lower("() -> Math.abs(count)");

        assertTrue(result.isError());
    }

    private Expression lower(String lambdaSource) throws Exception {
        var fx = JavacFixture.compile("""
                class T {
                    int count;
                    Runnable x = %s;
                }
                """.formatted(lambdaSource));
        var scope = fx.scopeOfInitializer("x");
        var lambda = (LambdaExpressionTree) scope.path().getLeaf();

        var literals = new LiteralLowering(fx.javac, diagnostics);
        var constructors = new Constructors(fx.javac);
        var values = new ValueLowering(fx.javac, new VariableLowering(fx.javac, literals, constructors, diagnostics), literals, diagnostics);

        return new StatementLowering(values, diagnostics).lower(lambda.getBody(), scope);
    }

    private void stubErrors() {
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);
    }
}
