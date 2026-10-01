package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.TreePath;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.Unit;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.JavaDouble;
import ua.danyazero.obsession.blueprint.expression.TruncatingDivide;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class ValueLoweringTest {

    @Test
    void integerDivision_becomesTruncatingDivide() throws Exception {
        var fx = JavacFixture.compile("""
        class T { int x = 7 / 2; }
        """);
        var diagnostics = mock(Diagnostics.class);
        var lowering = new ValueLowering(fx.javac, diagnostics);

        var scope = fx.scopeOfInitializer("x");
        var result = lowering.lower(scope.path().getLeaf(), scope);

        assertInstanceOf(TruncatingDivide.class, result);
        verifyNoInteractions(diagnostics);
    }

    @Test
    void stringConcat_wrapsDoubleOperand() throws Exception {
        var fx = JavacFixture.compile("""
        class T { String s = "a" + 1.5; }
        """);

        var diagnostics = mock(Diagnostics.class);
        var lowering = new ValueLowering(fx.javac, diagnostics);
        var scope = fx.scopeOfInitializer("s");

        var result = lowering.lower(scope.path().getLeaf(), scope);
        var bin = assertInstanceOf(BinaryExpression.class, result);
        assertInstanceOf(JavaDouble.class, bin.right());
    }

    @Test
    void unsupportedTree_reportsValueUnsupported_andReturnsErrorExpression() {
        var tree = Mockito.mock(Tree.class);
        var diagnostics = Mockito.mock(Diagnostics.class);

        var lowering = new ValueLowering(null, diagnostics);

        var unit = mock(CompilationUnitTree.class);
        when(unit.getKind()).thenReturn(Tree.Kind.COMPILATION_UNIT);

        var scope = new Scope(new Unit("test.Component", false), new TreePath(unit));

        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_UNSUPPORTED), any(Object[].class)))
                .thenReturn(Expression.ERROR);

        Expression result = lowering.lower(tree, scope);

        assertSame(Expression.ERROR, result);

        var at = ArgumentCaptor.forClass(TreePath.class);
        verify(diagnostics).error(at.capture(), eq(ErrorCode.VALUE_UNSUPPORTED), eq(tree));
        assertSame(tree, at.getValue().getLeaf());

        verifyNoMoreInteractions(diagnostics);
    }
}
