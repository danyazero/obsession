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
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.JavaDouble;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.TruncatingDivide;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class ValueLoweringTest {

    @Test
    void integerDivision_becomesTruncatingDivide() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { int x = 7 / 2; }
                """, "x", diagnostics);

        assertInstanceOf(TruncatingDivide.class, result);
        verifyNoInteractions(diagnostics);
    }

    @Test
    void stringConcat_wrapsDoubleOperand() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { String s = "a" + 1.5; }
                """, "s", diagnostics);

        verifyNoInteractions(diagnostics);
        var bin = assertInstanceOf(BinaryExpression.class, result);
        assertInstanceOf(JavaDouble.class, bin.right());
    }

    @Test
    void identifier_ofLocalVariable_isLocal() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { void m() { int a = 1; int b = a; } }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var variable = assertInstanceOf(VariableExpression.class, result);
        assertEquals("a", variable.name());
        assertEquals(VariableKind.LOCAL, variable.kind());
    }

    @Test
    void identifier_ofInstanceField_isField() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { int a = 1; int b = a; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var variable = assertInstanceOf(VariableExpression.class, result);
        assertEquals("a", variable.name());
        assertEquals(VariableKind.FIELD, variable.kind());
    }

    @Test
    void identifier_ofStateField_isState() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                import ua.danyazero.obsession.api.State;
                class T { @State int count = 1; int b = count; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var variable = assertInstanceOf(VariableExpression.class, result);
        assertEquals("count", variable.name());
        assertEquals(VariableKind.STATE, variable.kind());
        assertEquals(Set.of("state:count"), variable.reactiveRefs());
    }

    @Test
    void identifier_ofMethodParameter_isDefault() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { void m(int p) { int b = p; } }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var variable = assertInstanceOf(VariableExpression.class, result);
        assertEquals("p", variable.name());
        assertEquals(VariableKind.DEFAULT, variable.kind());
    }

    @Test
    void identifier_ofConstantField_isInlinedAsLiteral() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { static final int K = 5; int b = K; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var literal = assertInstanceOf(LiteralExpression.class, result);
        assertEquals(5, literal.value());
        assertEquals(LiteralKind.INT, literal.kind());
    }

    @Test
    void identifier_ofStaticNonConstantField_reportsError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("""
                class T { static int s = 5; int b = s; }
                """, "b", diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), argThat((Object name) -> name.toString().equals("s")));
    }

    @Test
    void identifier_insideBinary_isLoweredAsOperand() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { int a = 1; int b = a + 2; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var bin = assertInstanceOf(BinaryExpression.class, result);
        var left = assertInstanceOf(VariableExpression.class, bin.left());
        assertEquals(VariableKind.FIELD, left.kind());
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

    private static Expression lower(String source, String target, Diagnostics diagnostics) throws Exception {
        var fx = JavacFixture.compile(source);
        var scope = fx.scopeOfInitializer(target);

        return new ValueLowering(fx.javac, diagnostics).lower(scope.path().getLeaf(), scope);
    }

}
