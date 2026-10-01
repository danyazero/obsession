package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.TreePath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.Unit;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.Expression;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class ValueLoweringTest {

    @Test
    void unsupportedTree_reportsValueUnsupported_andReturnsErrorExpression() {
        var tree = Mockito.mock(Tree.class);
        var diagnostics = Mockito.mock(Diagnostics.class);

        var lowering = new ValueLowering(diagnostics);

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
