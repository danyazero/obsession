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
import ua.danyazero.obsession.blueprint.OperatorKind;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.AssignmentExpression;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.JavaDouble;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.TruncatingDivide;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.Map;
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
    void variableDeclaration_ofLocal_isLocal() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerDeclaration("""
                class T { void m() { int a = 1; } }
                """, "a", diagnostics);

        verifyNoInteractions(diagnostics);
        var variable = assertInstanceOf(VariableExpression.class, result);
        assertEquals("a", variable.name());
        assertEquals(VariableKind.LOCAL, variable.kind());
    }

    @Test
    void variableDeclaration_ofInstanceField_isField() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerDeclaration("""
                class T { int a = 1; }
                """, "a", diagnostics);

        verifyNoInteractions(diagnostics);
        var variable = assertInstanceOf(VariableExpression.class, result);
        assertEquals("a", variable.name());
        assertEquals(VariableKind.FIELD, variable.kind());
    }

    @Test
    void variableDeclaration_ofStateField_isState() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerDeclaration("""
                import ua.danyazero.obsession.api.State;
                class T { @State int count = 1; }
                """, "count", diagnostics);

        verifyNoInteractions(diagnostics);
        var variable = assertInstanceOf(VariableExpression.class, result);
        assertEquals("count", variable.name());
        assertEquals(VariableKind.STATE, variable.kind());
    }

    @Test
    void variableDeclaration_ofParameter_isDefault() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerDeclaration("""
                class T { void m(int p) { } }
                """, "p", diagnostics);

        verifyNoInteractions(diagnostics);
        var variable = assertInstanceOf(VariableExpression.class, result);
        assertEquals("p", variable.name());
        assertEquals(VariableKind.DEFAULT, variable.kind());
    }

    @Test
    void assignment_toLocal_wrapsLocalAndLiteral() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerAssignment("""
                class T { void m() { int a = 0; a = 5; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var over = assertInstanceOf(VariableExpression.class, assignment.over());
        assertEquals("a", over.name());
        assertEquals(VariableKind.LOCAL, over.kind());
        var value = assertInstanceOf(LiteralExpression.class, assignment.expression());
        assertEquals(5, value.value());
    }

    @Test
    void assignment_toStateField_hasStateKind() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerAssignment("""
                import ua.danyazero.obsession.api.State;
                class T { @State int count = 0; void m() { count = 1; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var over = assertInstanceOf(VariableExpression.class, assignment.over());
        assertEquals("count", over.name());
        assertEquals(VariableKind.STATE, over.kind());
        assertEquals(Set.of("state:count"), assignment.reactiveRefs());
    }

    @Test
    void assignment_toInstanceField_hasFieldKind() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerAssignment("""
                class T { int a = 0; void m() { a = 1; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var over = assertInstanceOf(VariableExpression.class, assignment.over());
        assertEquals(VariableKind.FIELD, over.kind());
    }

    @Test
    void assignment_valueIsBinary_isLoweredRecursively() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerAssignment("""
                import ua.danyazero.obsession.api.State;
                class T { @State int count = 0; void m() { count = count + 1; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var bin = assertInstanceOf(BinaryExpression.class, assignment.expression());
        assertEquals(OperatorKind.ADD, bin.kind());
        var left = assertInstanceOf(VariableExpression.class, bin.left());
        assertEquals(VariableKind.STATE, left.kind());
        assertInstanceOf(LiteralExpression.class, bin.right());
    }

    @Test
    void assignment_valueIsIntegerDivision_becomesTruncatingDivide() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerAssignment("""
                class T { void m() { int a = 0; a = 7 / 2; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        assertInstanceOf(TruncatingDivide.class, assignment.expression());
    }

    @Test
    void assignment_valueIsStaticNonConstantField_reportsErrorForValue() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lowerAssignment("""
                class T { static int s = 5; int a = 0; void m() { a = s; } }
                """, diagnostics);

        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        assertSame(Expression.ERROR, assignment.expression());
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), argThat((Object name) -> name.toString().equals("s")));
    }

    @Test
    void literal_int() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { int x = 42; }", "x", diagnostics);

        verifyNoInteractions(diagnostics);
        var literal = assertInstanceOf(LiteralExpression.class, result);
        assertEquals(42, literal.value());
        assertEquals(LiteralKind.INT, literal.kind());
    }

    @Test
    void literal_long() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { long x = 42L; }", "x", diagnostics);

        verifyNoInteractions(diagnostics);
        var literal = assertInstanceOf(LiteralExpression.class, result);
        assertEquals(42L, literal.value());
        assertEquals(LiteralKind.LONG, literal.kind());
    }

    @Test
    void literal_double() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { double x = 1.5; }", "x", diagnostics);

        verifyNoInteractions(diagnostics);
        var literal = assertInstanceOf(LiteralExpression.class, result);
        assertEquals(1.5, literal.value());
        assertEquals(LiteralKind.DOUBLE, literal.kind());
    }

    @Test
    void literal_string() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { String x = \"hi\"; }", "x", diagnostics);

        verifyNoInteractions(diagnostics);
        var literal = assertInstanceOf(LiteralExpression.class, result);
        assertEquals("hi", literal.value());
        assertEquals(LiteralKind.STRING, literal.kind());
    }

    @Test
    void literal_boolean() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { boolean x = true; }", "x", diagnostics);

        verifyNoInteractions(diagnostics);
        var literal = assertInstanceOf(LiteralExpression.class, result);
        assertEquals(true, literal.value());
        assertEquals(LiteralKind.BOOLEAN, literal.kind());
    }

    @Test
    void literal_char_reportsUnsupported() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_LITERAL_UNSUPPORTED), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("class T { char x = 'c'; }", "x", diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_LITERAL_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void binary_add_subtract_multiply_mapToOperators() throws Exception {
        var cases = Map.of(
                "1 + 2", OperatorKind.ADD,
                "5 - 2", OperatorKind.SUBTRACT,
                "3 * 2", OperatorKind.MULTIPLY);

        for (var entry : cases.entrySet()) {
            var diagnostics = mock(Diagnostics.class);
            var result = lower("class T { int x = " + entry.getKey() + "; }", "x", diagnostics);

            verifyNoInteractions(diagnostics);
            var bin = assertInstanceOf(BinaryExpression.class, result, entry.getKey());
            assertEquals(entry.getValue(), bin.kind(), entry.getKey());
            assertInstanceOf(LiteralExpression.class, bin.left());
            assertInstanceOf(LiteralExpression.class, bin.right());
        }
    }

    @Test
    void binary_floatingDivision_isPlainDivide() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { double x = 7.0 / 2; }", "x", diagnostics);

        verifyNoInteractions(diagnostics);
        var bin = assertInstanceOf(BinaryExpression.class, result);
        assertEquals(OperatorKind.DIVIDE, bin.kind());
    }

    @Test
    void binary_stringConcat_leavesNonFloatingOperandsUnwrapped() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { String s = \"a\" + 1; }", "s", diagnostics);

        verifyNoInteractions(diagnostics);
        var bin = assertInstanceOf(BinaryExpression.class, result);
        assertInstanceOf(LiteralExpression.class, bin.left());
        assertInstanceOf(LiteralExpression.class, bin.right());
    }

    @Test
    void binary_unsupportedOperator_reportsError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_OPERATOR_UNSUPPORTED), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("class T { int x = 7 % 2; }", "x", diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_OPERATOR_UNSUPPORTED), eq(Tree.Kind.REMAINDER));
    }

    @Test
    void binary_errorOperand_propagatesError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("""
                class T { static int s = 5; int b = s + 1; }
                """, "b", diagnostics);

        assertSame(Expression.ERROR, result);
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

    private static Expression lowerDeclaration(String source, String target, Diagnostics diagnostics) throws Exception {
        var fx = JavacFixture.compile(source);
        var scope = fx.scopeOfDeclaration(target);

        return new ValueLowering(fx.javac, diagnostics).lower(scope.path().getLeaf(), scope);
    }

    private static Expression lowerAssignment(String source, Diagnostics diagnostics) throws Exception {
        var fx = JavacFixture.compile(source);
        var scope = fx.scopeOfAssignment();

        return new ValueLowering(fx.javac, diagnostics).lower(scope.path().getLeaf(), scope);
    }

    private static Expression lower(String source, String target, Diagnostics diagnostics) throws Exception {
        var fx = JavacFixture.compile(source);
        var scope = fx.scopeOfInitializer(target);

        return new ValueLowering(fx.javac, diagnostics).lower(scope.path().getLeaf(), scope);
    }

}
