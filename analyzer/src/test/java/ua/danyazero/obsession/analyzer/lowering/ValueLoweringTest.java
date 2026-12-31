package ua.danyazero.obsession.analyzer.lowering;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.TreePath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.Owner;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.NumericType;
import ua.danyazero.obsession.blueprint.StandardFunction;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.UnaryOperator;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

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

        assertInstanceOf(TruncatingDivide.class, inInt(result));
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
    void identifier_ofMethodParameter_isLocal() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { void m(int p) { int b = p; } }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var variable = assertInstanceOf(VariableExpression.class, result);
        assertEquals("p", variable.name());
        assertEquals(VariableKind.LOCAL, variable.kind());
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

    @ParameterizedTest
    @ValueSource(strings = {"LIMITS", "T.LIMITS", "Defaults.LIMITS"})
    void staticFinalFieldOfACrossingType_isASharedConstant(String read) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                public class T {
                    public record Limits(int max) { }
                    public static class Defaults { public static final Limits LIMITS = new Limits(3); }
                    public static final Limits LIMITS = new Limits(5);
                    Limits b = %s;
                }
                """.formatted(read), "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var constant = assertInstanceOf(SharedConstant.class, result);
        assertEquals(read.startsWith("Defaults") ? "T.Defaults#LIMITS" : "T#LIMITS", constant.key());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "public class T { static final Integer N = Integer.valueOf(1); Integer b = N; }",
            "class T { public static final Integer N = Integer.valueOf(1); Integer b = N; }",
            "public class T { static class D { public static final Integer N = Integer.valueOf(1); } Integer b = D.N; }"
    })
    void sharedConstantThatIsNotPublic_reportsError(String source) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_CONSTANT_NOT_PUBLIC), any(Object[].class)))
                .thenReturn(Expression.ERROR);

        assertSame(Expression.ERROR, lower(source, "b", diagnostics));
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
        var bin = assertInstanceOf(BinaryExpression.class, inInt(result));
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
    void variableDeclaration_ofParameter_isLocal() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerDeclaration("""
                class T { void m(int p) { } }
                """, "p", diagnostics);

        verifyNoInteractions(diagnostics);
        var variable = assertInstanceOf(VariableExpression.class, result);
        assertEquals("p", variable.name());
        assertEquals(VariableKind.LOCAL, variable.kind());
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
        var bin = assertInstanceOf(BinaryExpression.class, inInt(assignment.expression()));
        assertEquals(BinaryOperator.ADD, bin.kind());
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
        assertInstanceOf(TruncatingDivide.class, inInt(assignment.expression()));
    }

    @Test
    void assignment_valueIsStaticNonConstantField_propagatesError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lowerAssignment("""
                class T { static int s = 5; int a = 0; void m() { a = s; } }
                """, diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), argThat((Object name) -> name.toString().equals("s")));
    }

    @Test
    void compoundAssignment_toLocal_expandsToAssignmentOfBinary() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerCompoundAssignment("""
                class T { void m() { int a = 0; a += 5; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var over = assertInstanceOf(VariableExpression.class, assignment.over());
        assertEquals("a", over.name());
        assertEquals(VariableKind.LOCAL, over.kind());
        var bin = assertInstanceOf(BinaryExpression.class, inInt(assignment.expression()));
        assertEquals(BinaryOperator.ADD, bin.kind());
        assertEquals(over, bin.left());
        var value = assertInstanceOf(LiteralExpression.class, bin.right());
        assertEquals(5, value.value());
    }

    @Test
    void compoundAssignment_operators_mapToOperatorKinds() throws Exception {
        var cases = Map.of(
                "+=", BinaryOperator.ADD,
                "-=", BinaryOperator.SUBTRACT,
                "*=", BinaryOperator.MULTIPLY,
                "/=", BinaryOperator.DIVIDE);

        for (var entry : cases.entrySet()) {
            var diagnostics = mock(Diagnostics.class);
            var result = lowerCompoundAssignment("""
                    class T { void m() { double a = 0; a %s 2; } }
                    """.formatted(entry.getKey()), diagnostics);

            verifyNoInteractions(diagnostics);
            var assignment = assertInstanceOf(AssignmentExpression.class, result, entry.getKey());
            var bin = assertInstanceOf(BinaryExpression.class, assignment.expression(), entry.getKey());
            assertEquals(entry.getValue(), bin.kind(), entry.getKey());
        }
    }

    @Test
    void compoundAssignment_toStateField_hasStateKindAndReactiveRefs() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerCompoundAssignment("""
                import ua.danyazero.obsession.api.State;
                class T { @State int count = 0; void m() { count += 1; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var over = assertInstanceOf(VariableExpression.class, assignment.over());
        assertEquals(VariableKind.STATE, over.kind());
        assertEquals(Set.of("state:count"), assignment.reactiveRefs());
    }

    @Test
    void compoundAssignment_toInstanceField_hasFieldKind() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerCompoundAssignment("""
                class T { int a = 0; void m() { a -= 1; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var over = assertInstanceOf(VariableExpression.class, assignment.over());
        assertEquals(VariableKind.FIELD, over.kind());
    }

    @Test
    void compoundAssignment_compoundRightSide_isParenthesized() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerCompoundAssignment("""
                class T { void m() { int a = 0; a *= 1 + 2; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var bin = assertInstanceOf(BinaryExpression.class, inInt(assignment.expression()));
        assertEquals(BinaryOperator.MULTIPLY, bin.kind());
        var paren = assertInstanceOf(ParenthesisExpression.class, bin.right());
        assertInstanceOf(BinaryExpression.class, inInt(paren.expression()));
    }

    @Test
    void compoundAssignment_simpleRightSide_isNotParenthesized() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerCompoundAssignment("""
                class T { void m() { int a = 0; int b = 1; a += b; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var bin = assertInstanceOf(BinaryExpression.class, inInt(assignment.expression()));
        assertInstanceOf(VariableExpression.class, bin.right());
    }

    @Test
    void compoundAssignment_integerDivision_becomesTruncatingDivide() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerCompoundAssignment("""
                class T { void m() { int a = 7; a /= 2; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var divide = assertInstanceOf(TruncatingDivide.class, inInt(assignment.expression()));
        assertEquals(assignment.over(), divide.left());
    }

    @Test
    void compoundAssignment_floatingDivision_isPlainDivide() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerCompoundAssignment("""
                class T { void m() { double a = 7; a /= 2; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var bin = assertInstanceOf(BinaryExpression.class, assignment.expression());
        assertEquals(BinaryOperator.DIVIDE, bin.kind());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "int r = n + 1;          | true",
            "int r = n - 1;          | true",
            "int r = n * 2;          | true",
            "int r = n / 2;          | true",
            "int r = -n;             | true",
            "int r = i + 1;          | true",
            "int r = n++;            | true",
            "int r = --n;            | true",
            "int r = i++;            | true",
            "long r = l + 1;         | false",
            "long r = l * n;         | false",
            "long r = l / 2;         | false",
            "long r = -l;            | false",
            "long r = l++;           | false",
            "double r = --d;         | false",
            "double r = d * n;       | false",
            "boolean r = n < 1;      | false",
            "String r = s + n;       | false",
    })
    void resultOfAnIntOperator_isAnIntResult(String member, boolean isIntResult) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { int n = 1; Integer i = 1; long l = 1L; double d = 1.5; String s = \"a\"; " + member + " }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        assertEquals(isIntResult, result instanceof ArithmeticResult);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "short r = s++;          | SHORT",
            "short r = --s;          | SHORT",
            "byte r = b--;           | BYTE",
            "short r = h++;          | SHORT",
            "int r = s + b;          | INT",
            "int r = -b;             | INT",
    })
    void resultOfAShortOrAByte_isWrappedToTheTypeThatJavaGives(String member, NumericType type) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { short s = 1; byte b = 1; Short h = 1; " + member + " }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        assertEquals(type, assertInstanceOf(ArithmeticResult.class, result).type());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "int r = n % 3;          | IntegralRemainder",
            "long r = l % 3;         | IntegralRemainder",
            "int r = s % b;          | IntegralRemainder",
            "int r = i % 3;          | IntegralRemainder",
            "double r = d % 2;       | BinaryExpression",
            "double r = n % 2.5;     | BinaryExpression",
    })
    void remainder_isIntegralForAnIntegralType_andTheJavaScriptRemainderOtherwise(String member, String remainder) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { int n = 7; long l = 7; short s = 7; byte b = 2; Integer i = 7; double d = 7.5; " + member + " }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        assertEquals(remainder, result.getClass().getSimpleName());
        if (result instanceof BinaryExpression binary) {
            assertEquals(BinaryOperator.REMAINDER, binary.kind());
        }
    }

    @Test
    void remainderOfAWrapper_checksTheWrapperForNull() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { Integer i = 7; int r = i % 3; }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        assertInstanceOf(NonNull.class, assertInstanceOf(IntegralRemainder.class, result).left());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "int a = 1; a += 1.5;     | DOUBLE | INT  | BinaryExpression",
            "int a = 1; a %= 2.5;     | DOUBLE | INT  | BinaryExpression",
            "short a = 1; a %= 3;     | INT    | SHORT | IntegralRemainder",
            "int a = 1; a -= l;       | LONG   | INT  | BinaryExpression",
            "long a = 1; a *= 1.5;    | DOUBLE | LONG | BinaryExpression",
            "short a = 1; a += 1;     | INT    | SHORT | ArithmeticResult",
            "short a = 1; a *= 1.5;   | DOUBLE | SHORT | BinaryExpression",
            "byte a = 1; a -= l;      | LONG   | BYTE  | BinaryExpression",
            "byte a = 1; a /= 2;      | INT    | BYTE  | ArithmeticResult",
            "int a = 1; a /= 2.5;     | DOUBLE | INT  | BinaryExpression",
            "int a = 1; a /= l;       | LONG   | INT  | TruncatingDivide",
    })
    void compoundAssignment_toANarrowerNumber_castsTheResult_likeJava(String statements, NumericType from, NumericType to, String operation) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerCompoundAssignment("class T { long l = 2; void m() { " + statements + " } }", diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var cast = assertInstanceOf(NumericCast.class, assignment.expression());
        assertEquals(from, cast.from());
        assertEquals(to, cast.to());
        assertEquals(operation, cast.value().getClass().getSimpleName());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "int a = 1; a += 1;      | ArithmeticResult",
            "int a = 1; a /= 2;      | ArithmeticResult",
            "long a = 1; a += 1;     | BinaryExpression",
            "long a = 1; a /= 2;     | TruncatingDivide",
            "int a = 1; a %= 2;      | IntegralRemainder",
            "long a = 1; a %= l;     | IntegralRemainder",
            "double a = 1; a %= 2;   | BinaryExpression",
            "double a = 1; a += 1;   | BinaryExpression",
            "double a = 1; a /= l;   | BinaryExpression",
            "Integer a = 1; a += 1;  | ArithmeticResult",
    })
    void compoundAssignment_toAWiderOrTheSameNumber_isNotCast(String statements, String operation) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerCompoundAssignment("class T { long l = 2; void m() { " + statements + " } }", diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        assertEquals(operation, assignment.expression().getClass().getSimpleName());
    }

    @Test
    void compoundAssignment_stringConcat_wrapsDoubleOperand() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerCompoundAssignment("""
                class T { void m() { String s = "a"; s += 1.5; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var bin = assertInstanceOf(BinaryExpression.class, assignment.expression());
        assertEquals(BinaryOperator.ADD, bin.kind());
        assertInstanceOf(JavaDouble.class, bin.right());
    }

    @Test
    void compoundAssignment_errorOperand_propagatesError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lowerCompoundAssignment("""
                class T { static int s = 5; void m() { int a = 0; a += s; } }
                """, diagnostics);

        assertSame(Expression.ERROR, result);
    }

    @Test
    void compoundAssignment_unsupportedOperator_reportsError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_OPERATOR_UNSUPPORTED), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lowerCompoundAssignment("""
                class T { void m() { int a = 0; a <<= 2; } }
                """, diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_OPERATOR_UNSUPPORTED), eq(Tree.Kind.LEFT_SHIFT_ASSIGNMENT));
    }

    @Test
    void compoundAssignment_staticNonConstantTarget_reportsErrorAndReturnsIt() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lowerCompoundAssignment("""
                class T { static int s = 5; void m() { s += 1; } }
                """, diagnostics);

        assertSame(Expression.ERROR, result);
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

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "int r = (int) d;        | DOUBLE | INT    | false",
            "long r = (long) d;      | DOUBLE | LONG   | false",
            "int r = (int) l;        | LONG   | INT    | false",
            "double r = (double) l;  | LONG   | DOUBLE | false",
            "long r = (long) n;      | INT    | LONG   | false",
            "double r = (double) n;  | INT    | DOUBLE | false",
            "int r = (int) n;        | INT    | INT    | false",
            "int r = (int) i;        | INT    | INT    | true",
            "double r = (double) i;  | INT    | DOUBLE | true",
            "long r = (long) w;      | LONG   | LONG   | true",
            "double r = (double) v;  | DOUBLE | DOUBLE | true",
            "short r = (short) n;    | INT    | SHORT  | false",
            "byte r = (byte) d;      | DOUBLE | BYTE   | false",
            "byte r = (byte) s;      | SHORT  | BYTE   | false",
            "short r = (short) b;    | BYTE   | SHORT  | false",
            "int r = (int) s;        | SHORT  | INT    | false",
            "long r = (long) b;      | BYTE   | LONG   | false",
            "int r = (int) h;        | SHORT  | INT    | true",
            "float r = (float) d;    | DOUBLE | FLOAT  | false",
            "float r = (float) n;    | INT    | FLOAT  | false",
            "int r = (int) f;        | FLOAT  | INT    | false",
            "double r = (double) f;  | FLOAT  | DOUBLE | false",
    })
    void cast_ofANumber_isANumericCast_thatChecksAWrapper(String member, NumericType from, NumericType to, boolean isChecked) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { int n = 1; long l = 1L; double d = 1.5; float f = 1.5f; short s = 1; byte b = 1; Integer i = 1; Long w = 1L; Double v = 1.5; Short h = 1; "
                + member + " }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        var cast = assertInstanceOf(NumericCast.class, result);
        assertEquals(from, cast.from());
        assertEquals(to, cast.to());
        assertEquals(isChecked, cast.value() instanceof NonNull);
        assertInstanceOf(VariableExpression.class, cast.value().unchecked());
    }

    @Test
    void cast_ofASum_keepsItsParentheses() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { double d = 1.5; int r = (int) (d * 2); }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        var cast = assertInstanceOf(NumericCast.class, result);
        var sum = assertInstanceOf(ParenthesisExpression.class, cast.value());
        assertInstanceOf(BinaryExpression.class, sum.expression());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "char r = (char) n;",
            "int r = (int) c;",
            "Integer r = (Integer) n;",
            "String r = (String) o;",
    })
    void cast_toOrFromAnotherType_reportsError(String member) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), any(ErrorCode.class), any(Object[].class))).thenReturn(Expression.ERROR);
        var result = lower("class T { int n = 1; double d = 1.5; char c = 'c'; float f = 1; Object o = \"a\"; " + member + " }", "r", diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_CAST_UNSUPPORTED), any(Object[].class));
        verifyNoMoreInteractions(diagnostics);
    }

    @Test
    void literal_float_isAFloat() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { float x = 0.1f; }", "x", diagnostics);

        verifyNoInteractions(diagnostics);
        var literal = assertInstanceOf(LiteralExpression.class, result);
        assertEquals(LiteralKind.FLOAT, literal.kind());
        assertEquals(0.1f, literal.value());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "float r = p * 3;        | true",
            "float r = p + d;        | true",
            "float r = p / n;        | true",
            "float r = ++p;          | true",
            "float r = p--;          | true",
            "float r = w++;          | true",
            "float r = -p;           | false",
            "float r = p % 2;        | false",
            "boolean r = p < 1;      | false",
    })
    void resultOfAFloatOperator_isAFloatResult(String member, boolean isFloatResult) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var source = "class T { float p = 1; float d = 2; int n = 3; Float w = 1f; " + member + " }";
        var result = lower(source, "r", diagnostics);

        verifyNoInteractions(diagnostics);
        assertEquals(isFloatResult, result instanceof ArithmeticResult it && it.type() == NumericType.FLOAT);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "boolean r = p == n;         | 1",
            "boolean r = n < p;          | 1",
            "float r = p + l;            | 1",
            "float r = p % i;            | 1",
            "float r = true ? n : p;     | 1",
            "boolean r = p == 3;         | 0",
            "float r = p * s;            | 0",
            "double r = d + n;           | 0",
            "boolean r = p == 16777217;  | 1",
    })
    void intOrLong_nextToAFloat_isConvertedAsJavaDoes(String member, int conversions) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var source = "class T { float p = 1; int n = 3; long l = 3; Integer i = 3; short s = 3; double d = 2; " + member + " }";
        var result = lower(source, "r", diagnostics);

        verifyNoInteractions(diagnostics);
        assertEquals(conversions, result.toString().split("NumericCast\\[", -1).length - 1);
    }

    @Test
    void stringConcat_wrapsFloatOperandAsAFloat() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { float p = 1; String r = \"a\" + p; }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        assertInstanceOf(JavaFloat.class, assertInstanceOf(BinaryExpression.class, result).right());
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
                "1 + 2", BinaryOperator.ADD,
                "5 - 2", BinaryOperator.SUBTRACT,
                "3 * 2", BinaryOperator.MULTIPLY);

        for (var entry : cases.entrySet()) {
            var diagnostics = mock(Diagnostics.class);
            var result = lower("class T { int x = " + entry.getKey() + "; }", "x", diagnostics);

            verifyNoInteractions(diagnostics);
            var bin = assertInstanceOf(BinaryExpression.class, inInt(result), entry.getKey());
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
        assertEquals(BinaryOperator.DIVIDE, bin.kind());
    }

    @Test
    void binary_stringConcat_mergesAdjacentLiterals() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { String s = \"a\" + 1; }", "s", diagnostics);

        verifyNoInteractions(diagnostics);
        var literal = assertInstanceOf(LiteralExpression.class, result);
        assertEquals("a1", literal.value());
    }

    @Test
    void binary_stringConcat_leavesNonFloatingOperandsUnwrapped() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { int n = 1; String s = \"a\" + n; }", "s", diagnostics);

        verifyNoInteractions(diagnostics);
        var bin = assertInstanceOf(BinaryExpression.class, result);
        assertInstanceOf(LiteralExpression.class, bin.left());
        assertInstanceOf(VariableExpression.class, bin.right());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "int n = 1; String s = \"a\" + n;",
            "Integer n = 1; String s = \"a\" + n;",
            "boolean b = true; String s = \"a\" + b;",
            "String t = \"b\"; String s = t + \"a\";",
            "String s = \"a\" + null;",
            "Mood m = Mood.HAPPY; String s = \"a\" + m;",
            "boolean f; int n = 1; String s = \"a\" + (f ? n : \"x\");",
            "boolean f; Mood m; String s = \"a\" + (f ? m : \"x\");",
            "boolean f; boolean g; int n = 1; String s = \"a\" + (f ? (g ? n : \"y\") : \"x\");",
            "boolean f; boolean g; int n = 1; String s = \"a\" + (f ? \"x\" : g ? true : n);",
            "boolean f; int n = 1; String s = \"a\" + (f ? n : null);",
            "boolean f; Item i; String s = \"a\" + (f ? i.id() : \"x\");",
    })
    void binary_stringConcat_ofAValueWithTheSameTextInTheBrowser_isLowered(String members) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        lower("enum Mood { HAPPY } record Item(int id) {} class T { " + members + " }", "s", diagnostics);

        verifyNoInteractions(diagnostics);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Item i = new Item(1); String s = \"a\" + i;|i|Item",
            "java.util.List<String> l = null; String s = l + \"a\";|l|java.util.List<java.lang.String>",
            "Named n = Named.ANN; String s = \"a\" + n;|n|Named",
            "java.time.Instant t = null; String s = \"a\" + t;|t|java.time.Instant",
            "Object o = null; String s = \"a\" + o;|o|java.lang.Object",
            "Item i; String s = \"a\" + ((i));|i|Item",
            "boolean f; Item i; String s = \"a\" + (f ? i : \"x\");|i|Item",
            "boolean f; Item i; String s = \"a\" + (f ? \"x\" : i);|i|Item",
            "boolean f; boolean g; Item i; String s = \"a\" + (f ? (g ? 1 : i) : \"x\");|i|Item",
            "boolean f; Named n; String s = \"a\" + (f ? n : \"x\");|n|Named",
    })
    void binary_stringConcat_ofAnObject_reportsError(String row) throws Exception {
        var parts = row.split("\\|");
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_TEXT_OBJECT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("""
                record Item(int id) {}
                enum Named { ANN; @Override public String toString() { return "Ann"; } }
                class T { %s }
                """.formatted(parts[0]), "s", diagnostics);

        assertSame(Expression.ERROR, result);
        var captor = ArgumentCaptor.forClass(Object[].class);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_TEXT_OBJECT), captor.capture());
        assertEquals(parts[1], captor.getValue()[0].toString());
        assertEquals(parts[2], captor.getValue()[1]);
    }

    @Test
    void binary_stringConcat_ofATernaryOfObjects_reportsEveryBranch() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_TEXT_OBJECT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("""
                record Item(int id) {}
                class T { boolean f; Item i; java.time.Instant t; String s = "a" + (f ? i : t); }
                """, "s", diagnostics);

        assertSame(Expression.ERROR, result);
        var captor = ArgumentCaptor.forClass(Object[].class);
        verify(diagnostics, times(2)).error(any(TreePath.class), eq(ErrorCode.VALUE_TEXT_OBJECT), captor.capture());
        assertEquals("i", captor.getAllValues().get(0)[0].toString());
        assertEquals("t", captor.getAllValues().get(1)[0].toString());
    }

    @Test
    void binary_stringConcat_ofATernaryOfANumberAndAString_writesEachBranchAsText() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { boolean f; double d; int n; String s = "a" + (f ? d : (n)); String t = "a" + (f ? d : "x"); }
                """, "t", diagnostics);

        verifyNoInteractions(diagnostics);
        var concat = assertInstanceOf(BinaryExpression.class, result);
        var parenthesis = assertInstanceOf(ParenthesisExpression.class, concat.right());
        var condition = assertInstanceOf(ConditionExpression.class, parenthesis.expression());
        assertInstanceOf(VariableExpression.class, condition.condition());
        assertInstanceOf(VariableExpression.class, assertInstanceOf(JavaDouble.class, condition.left()).value());
        assertEquals("x", assertInstanceOf(LiteralExpression.class, condition.right()).value());
    }

    @Test
    void binary_stringConcat_ofANumericTernary_isWrittenAsOneNumber() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { boolean f; double d; int n; String s = "a" + (f ? d : n); }
                """, "s", diagnostics);

        verifyNoInteractions(diagnostics);
        var concat = assertInstanceOf(BinaryExpression.class, result);
        var number = assertInstanceOf(JavaDouble.class, concat.right());
        var parenthesis = assertInstanceOf(ParenthesisExpression.class, number.value());
        var condition = assertInstanceOf(ConditionExpression.class, parenthesis.expression());
        assertInstanceOf(VariableExpression.class, condition.right());
    }

    @Test
    void compoundAssignment_ofATernaryOfANumberAndAString_isLowered() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerCompoundAssignment("""
                class T { boolean f; double d; void m() { String s = ""; s += f ? d : "x"; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var concat = assertInstanceOf(BinaryExpression.class, assignment.expression());
        var parenthesis = assertInstanceOf(ParenthesisExpression.class, concat.right());
        var condition = assertInstanceOf(ConditionExpression.class, parenthesis.expression());
        assertInstanceOf(JavaDouble.class, condition.left());
    }

    @Test
    void compoundAssignment_ofAnObjectToAString_reportsError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_TEXT_OBJECT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lowerCompoundAssignment("""
                record Item(int id) {}
                class T { Item i = new Item(1); void m() { String s = ""; s += i; } }
                """, diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_TEXT_OBJECT), any(Object[].class));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "int r = s.length();                 | STRING_LENGTH             | 1",
            "boolean r = s.isEmpty();            | STRING_IS_EMPTY           | 1",
            "boolean r = s.isBlank();            | STRING_IS_BLANK           | 1",
            "String r = s.trim();                | STRING_TRIM               | 1",
            "String r = s.strip();               | STRING_STRIP              | 1",
            "String r = s.toUpperCase();         | STRING_TO_UPPER_CASE      | 1",
            "String r = s.toLowerCase();         | STRING_TO_LOWER_CASE      | 1",
            "boolean r = s.contains(q);          | STRING_CONTAINS           | 2",
            "boolean r = s.startsWith(q);        | STRING_STARTS_WITH        | 2",
            "boolean r = s.endsWith(q);          | STRING_ENDS_WITH          | 2",
            "boolean r = s.equals(q);            | STRING_EQUALS             | 2",
            "boolean r = s.equals(null);         | STRING_EQUALS             | 2",
            "boolean r = s.equalsIgnoreCase(q);  | STRING_EQUALS_IGNORE_CASE | 2",
            "String r = s.substring(1);          | STRING_SUBSTRING_FROM     | 2",
            "String r = s.substring(1, 2);       | STRING_SUBSTRING          | 3",
    })
    void stringMethod_isAStandardCall_withItsReceiverFirst(String member, StandardFunction function, int arity) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { String s = \"a\"; String q = \"b\"; " + member + " }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        var call = assertInstanceOf(StandardCall.class, result);
        assertEquals(function, call.function());
        assertEquals(arity, call.arguments().size());
        assertEquals("s", assertInstanceOf(VariableExpression.class, assertInstanceOf(NonNull.class, call.arguments().getFirst()).value()).name());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "byte r = Byte.parseByte(s);          | BYTE_PARSE_BYTE   | false",
            "Byte r = Byte.valueOf(s);            | BYTE_VALUE_OF     | false",
            "short r = Short.parseShort(s);       | SHORT_PARSE_SHORT | false",
            "Short r = Short.valueOf(s);          | SHORT_VALUE_OF    | false",
            "int r = Integer.parseInt(s);         | INTEGER_PARSE_INT | false",
            "int r = java.lang.Integer.parseInt(s); | INTEGER_PARSE_INT | false",
            "Integer r = Integer.valueOf(s);      | INTEGER_VALUE_OF  | false",
            "long r = Long.parseLong(s);          | LONG_PARSE_LONG   | false",
            "Long r = Long.valueOf(s);            | LONG_VALUE_OF     | false",
            "float r = Float.parseFloat(s);       | FLOAT_PARSE_FLOAT | true",
            "Float r = Float.valueOf(s);          | FLOAT_VALUE_OF    | true",
            "double r = Double.parseDouble(s);    | DOUBLE_PARSE_DOUBLE | true",
            "Double r = Double.valueOf(s);        | DOUBLE_VALUE_OF   | true",
    })
    void parseOfAText_isAStandardCall_withoutAReceiver(String member, StandardFunction function, boolean isChecked) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { String s = \"1\"; " + member + " }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        var call = assertInstanceOf(StandardCall.class, result);
        assertEquals(function, call.function());
        assertEquals(1, call.arguments().size());
        assertEquals(isChecked, call.arguments().getFirst() instanceof NonNull);
        assertEquals("s", assertInstanceOf(VariableExpression.class, call.arguments().getFirst().unchecked()).name());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "int r = Math.abs(n);        | MATH_ABS_INT      | 0 | 0",
            "long r = Math.abs(l);       | MATH_ABS_LONG     | 0 | 0",
            "float r = Math.abs(p);      | MATH_ABS_FLOAT    | 0 | 0",
            "double r = Math.abs(d);     | MATH_ABS_DOUBLE   | 0 | 0",
            "int r = Math.max(n, 0);     | MATH_MAX_INT      | 0 | 0",
            "long r = Math.min(n, l);    | MATH_MIN_LONG     | 0 | 0",
            "float r = Math.min(n, p);   | MATH_MIN_FLOAT    | 0 | 1",
            "double r = Math.max(n, d);  | MATH_MAX_DOUBLE   | 0 | 0",
            "int r = Math.max(i, n);     | MATH_MAX_INT      | 1 | 0",
            "int r = Math.round(p);      | MATH_ROUND_FLOAT  | 0 | 0",
            "long r = Math.round(d);     | MATH_ROUND_DOUBLE | 0 | 0",
            "double r = Math.ceil(n);    | MATH_CEIL         | 0 | 0",
            "double r = Math.exp(i);     | MATH_EXP          | 1 | 0",
            "double r = Math.pow(d, 2);  | MATH_POW          | 0 | 0",
    })
    void mathCall_isTheOverloadThatJavaChooses(String member, StandardFunction function, int checks, int conversions) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var source = "class T { int n = 1; long l = 1; float p = 1; double d = 1; Integer i = 1; " + member + " }";
        var result = lower(source, "r", diagnostics);

        verifyNoInteractions(diagnostics);
        assertEquals(function, assertInstanceOf(StandardCall.class, result).function());
        assertEquals(checks, result.toString().split("NonNull\\[", -1).length - 1);
        assertEquals(conversions, result.toString().split("NumericCast\\[", -1).length - 1);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "int r = s.length();                   | true",
            "String r = i.name();                  | true",
            "int r = i.name().length();            | true",
            "int r = (f ? s : \"x\").length();     | true",
            "int r = \"a\".length();               | false",
            "int r = (s + q).length();             | false",
            "int r = s.trim().length();            | false",
            "String r = Mood.SAD.name();           | false",
            "String r = new Item(\"a\").name();    | false",
            "int r = (f ? \"y\" : \"x\").length(); | false",
    })
    void receiver_isChecked_unlessItIsNeverNull(String member, boolean isChecked) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("record Item(String name) {} enum Mood { SAD } class T { String s = \"a\"; String q = \"b\"; boolean f; "
                + "Item i = new Item(\"a\"); " + member + " }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        var receiver = switch (result) {
            case StandardCall call -> call.arguments().getFirst();
            case MemberExpression access -> access.of();
            default -> throw new AssertionError(result);
        };
        assertEquals(isChecked, receiver instanceof NonNull);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "boolean r = s.contains(q);          | true",
            "boolean r = s.startsWith(q);        | true",
            "boolean r = s.endsWith(q);          | true",
            "boolean r = s.contains(\"x\");      | false",
            "boolean r = s.equals(q);            | false",
            "boolean r = s.equalsIgnoreCase(q);  | false",
            "String r = s.substring(i);          | true",
            "String r = s.substring(n);          | false",
    })
    void argument_isChecked_onlyIfJavaDoesNotTakeNull(String member, boolean isChecked) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { String s = \"a\"; String q = \"b\"; Integer i = 1; int n = 1; " + member + " }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        assertEquals(isChecked, assertInstanceOf(StandardCall.class, result).arguments().get(1) instanceof NonNull);
    }

    @Test
    void stringMethod_ofAConcatenationAndOfAnotherCall_keepsTheReceiverAsItIs() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { String a; String b; boolean r = (a + b).trim().toUpperCase().startsWith(\"X\"); }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        var startsWith = assertInstanceOf(StandardCall.class, result);
        assertEquals(StandardFunction.STRING_STARTS_WITH, startsWith.function());
        var upper = assertInstanceOf(StandardCall.class, startsWith.arguments().getFirst());
        assertEquals(StandardFunction.STRING_TO_UPPER_CASE, upper.function());
        var trim = assertInstanceOf(StandardCall.class, upper.arguments().getFirst());
        assertEquals(StandardFunction.STRING_TRIM, trim.function());
        var parenthesis = assertInstanceOf(ParenthesisExpression.class, trim.arguments().getFirst());
        assertInstanceOf(BinaryExpression.class, parenthesis.expression());
        assertEquals("X", assertInstanceOf(LiteralExpression.class, startsWith.arguments().get(1)).value());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "char r = s.charAt(0);                                 | charAt(int)",
            "String r = s.toUpperCase(java.util.Locale.ROOT);      | toUpperCase(Locale)",
            "String r = s.replace(\"a\", \"b\");                   | replace(CharSequence, CharSequence)",
            "boolean r = s.startsWith(\"a\", 1);                    | startsWith(String, int)",
            "String r = s.repeat(2);                               | repeat(int)",
            "String r = String.valueOf(new char[0], 0, 0);         | valueOf(char[], int, int)",
            "String r = String.valueOf(new char[0]);               | valueOf(char[])",
            "String r = String.valueOf(null);                      | valueOf(char[])",
            "int r = s.hashCode();                                 | hashCode()",
    })
    void stringMethodOutsideTheTable_reportsError_withTheSupportedMethods(String member, String signature) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STANDARD_CALL_UNSUPPORTED), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("class T { String s = \"a\"; " + member + " }", "r", diagnostics);

        assertSame(Expression.ERROR, result);
        var captor = ArgumentCaptor.forClass(Object[].class);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_STANDARD_CALL_UNSUPPORTED), captor.capture());
        assertEquals(signature, captor.getValue()[0]);
        assertEquals("java.lang.String", captor.getValue()[1].toString());
        assertEquals("length(), isEmpty(), contains(CharSequence), startsWith(String), endsWith(String), substring(int), "
                + "substring(int, int), trim(), strip(), "
                + "isBlank(), toUpperCase(), toLowerCase(), equalsIgnoreCase(String), equals(Object)", captor.getValue()[2]);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "boolean r = i.equals(2);                 | INTEGER_EQUALS | 2",
            "boolean r = i.equals(n);                 | INTEGER_EQUALS | 2",
            "boolean r = l.equals(2L);                | LONG_EQUALS    | 2",
            "boolean r = d.equals(0.5);               | DOUBLE_EQUALS  | 2",
            "boolean r = b.equals(false);             | BOOLEAN_EQUALS | 2",
            "boolean r = m.equals(Mood.SAD);          | ENUM_EQUALS    | 2",
            "boolean r = m.equals(null);              | ENUM_EQUALS    | 2",
            "String r = m.name();                     | ENUM_NAME      | 1",
    })
    void equalsOfAWrapperOrAnEnum_andNameOfAnEnum_areStandardCalls(String member, StandardFunction function, int arity) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("enum Mood { HAPPY, SAD } class T { String s = \"a\"; int n = 1; Integer i = 1; "
                + "Long l = 1L; Double d = 1.0; Boolean b = true; Mood m = Mood.HAPPY; " + member + " }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        var call = assertInstanceOf(StandardCall.class, result);
        assertEquals(function, call.function());
        assertEquals(arity, call.arguments().size());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "boolean r = s.equals(i);                 | java.lang.String  | java.lang.Integer",
            "Object o = null; boolean r = s.equals(o); | java.lang.String | java.lang.Object",
            "boolean r = s.equals(m);                 | java.lang.String  | Mood",
            "boolean r = i.equals(l);                 | java.lang.Integer | java.lang.Long",
            "boolean r = i.equals(2L);                | java.lang.Integer | long",
            "boolean r = d.equals(1);                 | java.lang.Double  | int",
            "boolean r = m.equals(\"HAPPY\");         | Mood              | java.lang.String",
            "boolean r = m.equals(Other.HAPPY);       | Mood              | Other",
    })
    void equals_withAValueOfAnotherType_reportsError(String members, String left, String right) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_EQUALS_TYPE_MISMATCH), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("enum Mood { HAPPY } enum Other { HAPPY } class T { String s = \"a\"; "
                + "int n = 1; Integer i = 1; Long l = 1L; Double d = 1.0; Mood m; " + members + " }", "r", diagnostics);

        assertSame(Expression.ERROR, result);
        var captor = ArgumentCaptor.forClass(Object[].class);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_EQUALS_TYPE_MISMATCH), captor.capture());
        assertEquals(left, captor.getValue()[1]);
        assertEquals(right, captor.getValue()[2]);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "boolean r = n == 1;",
            "boolean r = i == n;",
            "boolean r = n != i;",
            "boolean r = d == 0.5;",
            "boolean r = f == true;",
            "boolean r = m == Mood.SAD;",
            "boolean r = m != o;",
            "boolean r = s == null;",
            "boolean r = null != a;",
            "boolean r = i == null;",
    })
    void equality_ofPrimitivesEnumsOrNull_isABinaryExpression(String member) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("record Item(int id) {} enum Mood { HAPPY, SAD } class T { int n = 1; Integer i = 1; double d = 1; "
                + "boolean f; String s = \"a\"; Item a = new Item(1); Mood m; Mood o; " + member + " }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        assertInstanceOf(BinaryExpression.class, result);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "boolean r = s == q;   | java.lang.String",
            "boolean r = s != q;   | java.lang.String",
            "boolean r = i == j;   | java.lang.Integer",
            "boolean r = l == k;   | java.lang.Long",
            "boolean r = d == e;   | java.lang.Double",
            "boolean r = f == g;   | java.lang.Boolean",
            "boolean r = a == c;   | Item",
            "boolean r = x != y;   | java.util.List<java.lang.String>",
    })
    void equality_ofTwoReferences_reportsError(String member, String type) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_REFERENCE_COMPARISON), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("record Item(int id) {} class T { String s = \"a\"; String q = \"b\"; Integer i = 1; Integer j = 2; "
                + "Long l = 1L; Long k = 2L; Double d = 1.0; Double e = 2.0; Boolean f = true; Boolean g = false; "
                + "Item a = new Item(1); Item c = new Item(1); java.util.List<String> x; java.util.List<String> y; " + member + " }",
                "r", diagnostics);

        assertSame(Expression.ERROR, result);
        var captor = ArgumentCaptor.forClass(Object[].class);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_REFERENCE_COMPARISON), captor.capture());
        assertEquals(type, captor.getValue()[1]);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "int r = i + 1;          | i",
            "int r = i + j;          | i j",
            "int r = (i) * 2;        | i",
            "boolean r = i < n;      | i",
            "boolean r = i == 3;     | i",
            "boolean r = n != i;     | i",
            "boolean r = i == null;  | ''",
            "boolean r = f && b;     | f",
            "'boolean r = b || f;'   | f",
            "boolean r = !f;         | f",
            "int r = -i;             | i",
            "int r = +i;             | i",
            "int r = f ? 1 : 2;      | f",
            "int r = b ? i : 0;      | i",
            "Integer r = b ? i : j;  | ''",
            "String r = f ? s : \"\";  | f",
            "String r = s + i;       | ''",
            "int r = n + 1;          | ''",
    })
    void wrapper_thatJavaUnboxes_isChecked_andNothingElse(String member, String checked) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { Integer i = 1; Integer j = 2; int n = 1; Boolean f = true; boolean b = true; String s = \"a\"; "
                + member + " }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        assertEquals(checked, String.join(" ", checked(result)));
    }

    private static List<String> checked(Expression value) {
        return switch (value) {
            case NonNull check when unwrapped(check.value()) instanceof VariableExpression variable -> List.of(variable.name());
            case ArithmeticResult result -> checked(result.value());
            case BinaryExpression binary -> Stream.of(binary.left(), binary.right()).flatMap(it -> checked(it).stream()).toList();
            case ConditionExpression condition -> Stream.of(condition.condition(), condition.left(), condition.right())
                    .flatMap(it -> checked(it).stream()).toList();
            case UnaryExpression unary -> checked(unary.operand());
            case ParenthesisExpression parenthesis -> checked(parenthesis.expression());
            default -> List.of();
        };
    }

    private static Expression inInt(Expression value) {
        var result = assertInstanceOf(ArithmeticResult.class, value);
        assertEquals(NumericType.INT, result.type());

        return result.value();
    }

    private static Expression unwrapped(Expression value) {
        return value instanceof ParenthesisExpression parenthesis ? unwrapped(parenthesis.expression()) : value;
    }

    @Test
    void equality_ofTwoReferences_withAnOperandThatIsAnError_reportsOnlyTheOperand() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), any(ErrorCode.class), any(Object[].class))).thenReturn(Expression.ERROR);
        var result = lower("class T { static String q = \"b\"; String s = \"a\"; boolean r = s == q; }", "r", diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), any(Object[].class));
        verify(diagnostics, never()).error(any(TreePath.class), eq(ErrorCode.VALUE_REFERENCE_COMPARISON), any(Object[].class));
    }

    @Test
    void objectsEquals_isOutsideTheSubset() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_UNSUPPORTED), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("class T { String s = \"a\"; boolean r = java.util.Objects.equals(s, \"a\"); }", "r", diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_UNSUPPORTED), any(Object[].class));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "int r = m.ordinal();               | ordinal()       | java.lang.Enum    | equals(Object), name()",
            "int r = Integer.parseInt(\"1\", 16); | parseInt(String, int) | java.lang.Integer | parseInt(String), valueOf(String), equals(Object)",
    })
    void otherMethodOfAWrapperOrAnEnum_reportsError_withTheSupportedMethods(String member, String signature, String owner,
                                                                                  String supported) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STANDARD_CALL_UNSUPPORTED), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("enum Mood { HAPPY } class T { Mood m; " + member + " }", "r", diagnostics);

        assertSame(Expression.ERROR, result);
        var captor = ArgumentCaptor.forClass(Object[].class);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_STANDARD_CALL_UNSUPPORTED), captor.capture());
        assertEquals(signature, captor.getValue()[0]);
        assertEquals(owner, captor.getValue()[1].toString());
        assertEquals(supported, captor.getValue()[2]);
    }

    @Test
    void equalsOfARecord_reportsError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_UNSUPPORTED), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("record Item(int id) {} class T { Item a = new Item(1); boolean r = a.equals(new Item(1)); }", "r", diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void stringValueOf_isAConcatenationWithAnEmptyString() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { int n = 1; String r = String.valueOf(n); }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        var concat = assertInstanceOf(BinaryExpression.class, result);
        assertEquals("", assertInstanceOf(LiteralExpression.class, concat.left()).value());
        assertEquals(BinaryOperator.ADD, concat.kind());
        assertEquals("n", assertInstanceOf(VariableExpression.class, concat.right()).name());
    }

    @Test
    void stringValueOf_ofADouble_writesItAsJavaWritesIt() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { double d = 1; String r = String.valueOf(d); }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        var concat = assertInstanceOf(BinaryExpression.class, result);
        assertInstanceOf(JavaDouble.class, concat.right());
    }

    @Test
    void stringValueOf_ofALiteral_isTheTextOfTheLiteral() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { String r = String.valueOf(true); }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        assertEquals("true", assertInstanceOf(LiteralExpression.class, result).value());
    }

    @Test
    void stringValueOf_ofARecord_reportsError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_TEXT_OBJECT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("record Item(int id) {} class T { Item a = new Item(1); String r = String.valueOf(a); }", "r", diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_TEXT_OBJECT), any(Object[].class));
    }

    @Test
    void stringMethod_withAnArgumentThatIsAnError_isAnError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("class T { static String q = \"b\"; String s = \"a\"; boolean r = s.contains(q); }", "r", diagnostics);

        assertSame(Expression.ERROR, result);
    }

    @Test
    void binary_unsupportedOperator_reportsError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_OPERATOR_UNSUPPORTED), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("class T { int x = 7 << 2; }", "x", diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_OPERATOR_UNSUPPORTED), eq(Tree.Kind.LEFT_SHIFT));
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
    void conditional_lowersConditionAndBothBranches() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { boolean flag = true; int x = flag ? 1 : 2; }
                """, "x", diagnostics);

        verifyNoInteractions(diagnostics);
        var conditional = assertInstanceOf(ConditionExpression.class, result);
        var condition = assertInstanceOf(VariableExpression.class, conditional.condition());
        assertEquals("flag", condition.name());
        assertEquals(VariableKind.FIELD, condition.kind());
        assertEquals(1, assertInstanceOf(LiteralExpression.class, conditional.left()).value());
        assertEquals(2, assertInstanceOf(LiteralExpression.class, conditional.right()).value());
    }

    @Test
    void conditional_withLiteralCondition_isLowered() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { String s = true ? \"a\" : \"b\"; }", "s", diagnostics);

        verifyNoInteractions(diagnostics);
        var conditional = assertInstanceOf(ConditionExpression.class, result);
        var condition = assertInstanceOf(LiteralExpression.class, conditional.condition());
        assertEquals(LiteralKind.BOOLEAN, condition.kind());
    }

    @Test
    void conditional_branchesAreLoweredRecursively() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { boolean flag = true; int x = flag ? 1 + 2 : 7 / 2; }
                """, "x", diagnostics);

        verifyNoInteractions(diagnostics);
        var conditional = assertInstanceOf(ConditionExpression.class, result);
        assertInstanceOf(BinaryExpression.class, inInt(conditional.left()));
        assertInstanceOf(TruncatingDivide.class, inInt(conditional.right()));
    }

    @Test
    void conditional_nested_isLoweredInFalseBranch() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { boolean a = true; boolean b = false; int x = a ? 1 : b ? 2 : 3; }
                """, "x", diagnostics);

        verifyNoInteractions(diagnostics);
        var conditional = assertInstanceOf(ConditionExpression.class, result);
        var nested = assertInstanceOf(ConditionExpression.class, conditional.right());
        assertEquals(2, assertInstanceOf(LiteralExpression.class, nested.left()).value());
    }

    @Test
    void conditional_asCompoundAssignmentOperand_isParenthesized() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerCompoundAssignment("""
                class T { boolean flag = true; void m() { int a = 1; a *= flag ? 2 : 3; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var bin = assertInstanceOf(BinaryExpression.class, inInt(assignment.expression()));
        var paren = assertInstanceOf(ParenthesisExpression.class, bin.right());
        assertInstanceOf(ConditionExpression.class, paren.expression());
    }

    @Test
    void conditional_withStateCondition_collectsReactiveRefs() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                import ua.danyazero.obsession.api.State;
                class T { @State boolean on = true; @State int n = 1; int x = on ? n : 0; }
                """, "x", diagnostics);

        verifyNoInteractions(diagnostics);
        var conditional = assertInstanceOf(ConditionExpression.class, result);
        assertEquals(Set.of("state:on", "state:n"), conditional.reactiveRefs());
    }

    @Test
    void conditional_errorCondition_propagatesError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_OPERATOR_UNSUPPORTED), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("""
                class T { int a = 1; int x = a << 2 > 0 ? 1 : 2; }
                """, "x", diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_OPERATOR_UNSUPPORTED), eq(Tree.Kind.LEFT_SHIFT));
    }

    @Test
    void conditional_errorTrueBranch_propagatesError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("""
                class T { static int s = 5; boolean flag = true; int x = flag ? s : 2; }
                """, "x", diagnostics);

        assertSame(Expression.ERROR, result);
    }

    @Test
    void conditional_errorFalseBranch_propagatesError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("""
                class T { static int s = 5; boolean flag = true; int x = flag ? 1 : s; }
                """, "x", diagnostics);

        assertSame(Expression.ERROR, result);
    }

    @Test
    void conditional_insideAssignment_isAssignedValue() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerAssignment("""
                class T { boolean flag = true; void m() { int a = 0; a = flag ? 1 : 2; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        assertInstanceOf(ConditionExpression.class, assignment.expression());
    }

    @Test
    void conditional_errorInsideAssignment_propagatesError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lowerAssignment("""
                class T { static int s = 5; boolean flag = true; void m() { int a = 0; a = flag ? s : 2; } }
                """, diagnostics);

        assertSame(Expression.ERROR, result);
    }

    @Test
    void unary_logicalComplement_mapsToNot() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { boolean a = true; boolean b = !a; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var unary = assertInstanceOf(UnaryExpression.class, result);
        assertEquals(UnaryOperator.NOT, unary.operator());
        var operand = assertInstanceOf(VariableExpression.class, unary.operand());
        assertEquals("a", operand.name());
    }

    @Test
    void unary_minus_mapsToNegate() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { int a = 1; int b = -a; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var unary = assertInstanceOf(UnaryExpression.class, inInt(result));
        assertEquals(UnaryOperator.NEGATE, unary.operator());
        assertInstanceOf(VariableExpression.class, unary.operand());
    }

    @Test
    void unary_plus_returnsOperandUnchanged() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { int a = 1; int b = +a; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var variable = assertInstanceOf(VariableExpression.class, result);
        assertEquals("a", variable.name());
    }

    @Test
    void unary_nested_isLoweredRecursively() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { boolean a = true; boolean b = !!a; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var outer = assertInstanceOf(UnaryExpression.class, result);
        var inner = assertInstanceOf(UnaryExpression.class, outer.operand());
        assertEquals(UnaryOperator.NOT, inner.operator());
    }

    @Test
    void unary_withStateOperand_collectsReactiveRefs() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                import ua.danyazero.obsession.api.State;
                class T { @State boolean on = true; boolean b = !on; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        assertEquals(Set.of("state:on"), result.reactiveRefs());
    }

    @ParameterizedTest
    @ValueSource(strings = {"++a", "a--", "a = 2", "a += 2", "-(a = 2)"})
    void writeOutsideAHandler_isReported_becauseRenderRunsAgain(String write) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);

        var result = lowerOutsideHandler("""
                class T { int a = 1; int b = %s; }
                """.formatted(write), "b", diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_WRITE_OUTSIDE_HANDLER), any(Tree.class));
        verifyNoMoreInteractions(diagnostics);
    }

    @Test
    void readOutsideAHandler_isNotAWrite() throws Exception {
        var diagnostics = mock(Diagnostics.class);

        var result = lowerOutsideHandler("""
                class T { final int a = 1; int b = -a + 1; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        assertInstanceOf(BinaryExpression.class, inInt(result));
    }

    @Test
    void unary_prefixIncrement_mapsToPreIncrement() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { void m() { int a = 1; int b = ++a; } }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var unary = assertInstanceOf(UnaryExpression.class, inInt(result));
        assertEquals(UnaryOperator.PREFIX_INCREMENT, unary.operator());
        var operand = assertInstanceOf(VariableExpression.class, unary.operand());
        assertEquals("a", operand.name());
    }

    @Test
    void unary_prefixDecrement_mapsToPreDecrement() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { void m() { int a = 1; int b = --a; } }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var unary = assertInstanceOf(UnaryExpression.class, inInt(result));
        assertEquals(UnaryOperator.PREFIX_DECREMENT, unary.operator());
    }

    @Test
    void unary_postfixIncrement_keepsOldValueSemantics() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { void m() { int a = 1; int b = a++; } }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var unary = assertInstanceOf(UnaryExpression.class, inInt(result));
        assertEquals(UnaryOperator.POSTFIX_INCREMENT, unary.operator());
        var operand = assertInstanceOf(VariableExpression.class, unary.operand());
        assertEquals("a", operand.name());
        assertEquals(VariableKind.LOCAL, operand.kind());
    }

    @Test
    void unary_postfixDecrement_mapsToPostDecrement() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { void m() { int a = 1; int b = a--; } }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var unary = assertInstanceOf(UnaryExpression.class, inInt(result));
        assertEquals(UnaryOperator.POSTFIX_DECREMENT, unary.operator());
    }

    @Test
    void unary_incrementOfStateField_isLowered() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                import ua.danyazero.obsession.api.State;
                class T { @State int count = 0; void m() { int b = ++count; } }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var unary = assertInstanceOf(UnaryExpression.class, inInt(result));
        var target = assertInstanceOf(VariableExpression.class, unary.operand());
        assertEquals(VariableKind.STATE, target.kind());
    }

    @Test
    void wrapper_passedToAPrimitiveComponentOfARecord_isChecked() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("record P(int a, Integer b) {} class T { Integer i = 1; P r = new P(i, i); }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        var record = assertInstanceOf(RecordValue.class, result);
        assertInstanceOf(NonNull.class, record.fields().get(0).value());
        assertInstanceOf(VariableExpression.class, record.fields().get(1).value());
    }

    @ParameterizedTest
    @CsvSource({"++i, true", "i--, true", "++n, false", "n--, false"})
    void step_ofAWrapper_checksTheValueThatItReads(String step, boolean checked) throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("class T { void m() { Integer i = 1; int n = 1; var r = " + step + "; } }", "r", diagnostics);

        verifyNoInteractions(diagnostics);
        var unary = assertInstanceOf(UnaryExpression.class, inInt(result));
        assertEquals(checked, unary.operand() instanceof NonNull);
        assertInstanceOf(VariableExpression.class, unary.operand().unchecked());
    }

    @Test
    void unary_unsupportedOperator_reportsError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_OPERATOR_UNSUPPORTED), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("""
                class T { int a = 1; int b = ~a; }
                """, "b", diagnostics);

        assertSame(Expression.ERROR, result);
        verify(diagnostics).error(any(TreePath.class), eq(ErrorCode.VALUE_OPERATOR_UNSUPPORTED), eq(Tree.Kind.BITWISE_COMPLEMENT));
    }

    @Test
    void unary_errorOperand_propagatesError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("""
                class T { static int s = 5; int b = -s; }
                """, "b", diagnostics);

        assertSame(Expression.ERROR, result);
    }

    @Test
    void member_thisField_lowersToFieldVariable() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { int a = 1; int b = this.a; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var variable = assertInstanceOf(VariableExpression.class, result);
        assertEquals("a", variable.name());
        assertEquals(VariableKind.FIELD, variable.kind());
    }

    @Test
    void member_thisStateField_isStateWithReactiveRefs() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                import ua.danyazero.obsession.api.State;
                class T { @State int count = 1; int b = this.count; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var variable = assertInstanceOf(VariableExpression.class, result);
        assertEquals(VariableKind.STATE, variable.kind());
        assertEquals(Set.of("state:count"), variable.reactiveRefs());
    }

    @Test
    void member_thisConstantField_isInlinedAsLiteral() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { static final int K = 5; int b = this.K; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        assertEquals(5, assertInstanceOf(LiteralExpression.class, result).value());
    }

    @Test
    void member_qualifiedConstant_isInlinedAsLiteral() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class T { static final int K = 5; int b = T.K; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        assertEquals(5, assertInstanceOf(LiteralExpression.class, result).value());
    }

    @Test
    void member_qualifiedEnumConstant_becomesEnumConstantExpression() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                enum Color { RED, GREEN }
                class T { Color c = Color.RED; }
                """, "c", diagnostics);

        verifyNoInteractions(diagnostics);
        var constant = assertInstanceOf(EnumConstantExpression.class, result);
        assertEquals("Color", constant.qualifiedName());
        assertEquals("RED", constant.constant());
    }

    @Test
    void member_enumConstantOfNestedEnum_usesQualifiedTypeName() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                package app;
                class T { enum Mode { ON, OFF } Mode m = Mode.OFF; }
                """, "m", diagnostics);

        verifyNoInteractions(diagnostics);
        var constant = assertInstanceOf(EnumConstantExpression.class, result);
        assertEquals("app.T.Mode", constant.qualifiedName());
        assertEquals("OFF", constant.constant());
    }

    @Test
    void member_enumConstantWithBody_usesEnumTypeName() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                enum Op { PLUS { int apply() { return 1; } }; abstract int apply(); }
                class T { Op o = Op.PLUS; }
                """, "o", diagnostics);

        verifyNoInteractions(diagnostics);
        var constant = assertInstanceOf(EnumConstantExpression.class, result);
        assertEquals("Op", constant.qualifiedName());
        assertEquals("PLUS", constant.constant());
    }

    @Test
    void member_enumConstantAssignedToField_isLoweredAsAssignmentValue() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerAssignment("""
                enum Color { RED, GREEN }
                class T { Color c; void m() { c = Color.GREEN; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var value = assertInstanceOf(EnumConstantExpression.class, assignment.expression());
        assertEquals("GREEN", value.constant());
    }

    @Test
    void member_thisStaticNonConstantField_reportsError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("""
                class T { static int s = 5; int b = this.s; }
                """, "b", diagnostics);

        assertSame(Expression.ERROR, result);
    }

    @Test
    void member_assignmentToThisStateField_hasStateKind() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lowerAssignment("""
                import ua.danyazero.obsession.api.State;
                class T { @State int count = 0; void m() { this.count = 1; } }
                """, diagnostics);

        verifyNoInteractions(diagnostics);
        var assignment = assertInstanceOf(AssignmentExpression.class, result);
        var over = assertInstanceOf(VariableExpression.class, assignment.over());
        assertEquals("count", over.name());
        assertEquals(VariableKind.STATE, over.kind());
    }

    @Test
    void member_onOtherObject_becomesMemberExpression() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class P { int x = 1; }
                class T { P p = new P(); int b = p.x; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var member = assertInstanceOf(MemberExpression.class, result);
        assertEquals("x", member.member());
        var of = assertInstanceOf(VariableExpression.class, assertInstanceOf(NonNull.class, member.of()).value());
        assertEquals("p", of.name());
        assertEquals(VariableKind.FIELD, of.kind());
    }

    @Test
    void member_onStateField_collectsReactiveRefs() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                import ua.danyazero.obsession.api.State;
                class P { int x = 1; }
                class T { @State P p = new P(); int b = p.x; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var member = assertInstanceOf(MemberExpression.class, result);
        assertEquals(Set.of("state:p"), member.reactiveRefs());
    }

    @Test
    void member_chained_isLoweredRecursively() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class Q { int y = 1; }
                class P { Q q = new Q(); }
                class T { P p = new P(); int b = p.q.y; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var outer = assertInstanceOf(MemberExpression.class, result);
        assertEquals("y", outer.member());
        var inner = assertInstanceOf(MemberExpression.class, assertInstanceOf(NonNull.class, outer.of()).value());
        assertEquals("q", inner.member());
        assertInstanceOf(VariableExpression.class, assertInstanceOf(NonNull.class, inner.of()).value());
    }

    @Test
    void member_onThisFieldObject_keepsMemberOfField() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var result = lower("""
                class P { int x = 1; }
                class T { P p = new P(); int b = this.p.x; }
                """, "b", diagnostics);

        verifyNoInteractions(diagnostics);
        var member = assertInstanceOf(MemberExpression.class, result);
        assertEquals("x", member.member());
        var of = assertInstanceOf(VariableExpression.class, assertInstanceOf(NonNull.class, member.of()).value());
        assertEquals("p", of.name());
        assertEquals(VariableKind.FIELD, of.kind());
    }

    @Test
    void member_errorTarget_propagatesError() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_STATIC_FIELD_NOT_CONSTANT), any(Object[].class)))
                .thenReturn(Expression.ERROR);
        var result = lower("""
                class P { int x = 1; }
                class T { static P s = new P(); int b = s.x; }
                """, "b", diagnostics);

        assertSame(Expression.ERROR, result);
    }

    @Test
    void unsupportedTree_reportsValueUnsupported_andReturnsErrorExpression() {
        var tree = Mockito.mock(Tree.class);
        var diagnostics = Mockito.mock(Diagnostics.class);

        var lowering = valueLowering(null, diagnostics);

        var unit = mock(CompilationUnitTree.class);
        when(unit.getKind()).thenReturn(Tree.Kind.COMPILATION_UNIT);

        var scope = new Scope(new Owner("test.Component", false), new TreePath(unit));

        when(diagnostics.error(any(TreePath.class), eq(ErrorCode.VALUE_UNSUPPORTED), any(Object[].class)))
                .thenReturn(Expression.ERROR);

        Expression result = lowering.lower(tree, scope);

        assertSame(Expression.ERROR, result);

        var at = ArgumentCaptor.forClass(TreePath.class);
        verify(diagnostics).error(at.capture(), eq(ErrorCode.VALUE_UNSUPPORTED), eq(tree));
        assertSame(tree, at.getValue().getLeaf());

        verifyNoMoreInteractions(diagnostics);
    }

    @Test
    void newRecord_becomesTheValueOfEachComponent_byItsName() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var value = assertInstanceOf(RecordValue.class, lower("""
                import ua.danyazero.obsession.api.State;
                record TaskData(int id, String data) { }
                class T { @State String draft; Object x = new TaskData(0, draft); }
                """, "x", diagnostics));

        assertEquals("TaskData", assertInstanceOf(TypeRef.Declared.class, value.type()).name());
        assertEquals("id", value.fields().get(0).field());
        assertEquals(0, assertInstanceOf(LiteralExpression.class, value.fields().get(0).value()).value());
        assertEquals("data", value.fields().get(1).field());
        assertEquals("draft", assertInstanceOf(VariableExpression.class, value.fields().get(1).value()).name());
        assertEquals(Set.of("state:draft"), value.reactiveRefs());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void listOf_becomesAListValue_withItsItemsInOrder() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var value = assertInstanceOf(ListValue.class, lower("""
                import ua.danyazero.obsession.api.State;
                import ua.danyazero.obsession.api.list.ReactiveList;
                class T { @State String draft; Object x = ReactiveList.of("a", draft); }
                """, "x", diagnostics));

        assertEquals("a", assertInstanceOf(LiteralExpression.class, value.items().get(0)).value());
        assertEquals("draft", assertInstanceOf(VariableExpression.class, value.items().get(1)).name());
        assertEquals(Set.of("state:draft"), value.reactiveRefs());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void listOfNothing_isAnEmptyListValue() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var value = assertInstanceOf(ListValue.class, lower("""
                import ua.danyazero.obsession.api.list.ReactiveList;
                class T { Object x = ReactiveList.of(); }
                """, "x", diagnostics));

        assertEquals(0, value.items().size());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void copyOf_isNotAValueThatTheBrowserCanCompute() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);

        assertSame(Expression.ERROR, lower("""
                import ua.danyazero.obsession.api.list.ReactiveList;
                class T { Object x = ReactiveList.copyOf(java.util.List.of()); }
                """, "x", diagnostics));
        verify(diagnostics).error(any(), eq(ErrorCode.VALUE_UNSUPPORTED), any(Object[].class));
    }

    @Test
    void newRecordInsideARecord_isLoweredTheSameWay() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        var value = assertInstanceOf(RecordValue.class, lower("""
                record Author(String name) { }
                record TaskData(int id, Author author) { }
                class T { Object x = new TaskData(0, new Author("me")); }
                """, "x", diagnostics));

        assertInstanceOf(RecordValue.class, value.fields().get(1).value());
        verifyNoInteractions(diagnostics);
    }

    @Test
    void newThatIsNotTheCanonicalConstructorOfARecord_isReported() throws Exception {
        var diagnostics = mock(Diagnostics.class);
        when(diagnostics.error(any(), any(), any(Object[].class))).thenReturn(Expression.ERROR);

        assertSame(Expression.ERROR, lower("""
                record TaskData(int id, String data) { TaskData(String data) { this(0, data); } }
                class T { Object x = new TaskData("a"); }
                """, "x", diagnostics));
        assertSame(Expression.ERROR, lower("""
                class T { Object x = new StringBuilder(); }
                """, "x", diagnostics));
        verify(diagnostics, times(2)).error(any(), eq(ErrorCode.VALUE_NEW_UNSUPPORTED), any(Object[].class));
    }

    private static Expression lowerOutsideHandler(String source, String target, Diagnostics diagnostics) throws Exception {
        var fx = JavacFixture.compile(source);
        var scope = fx.scopeOfInitializer(target);

        return valueLowering(fx.javac, diagnostics).lower(scope.path().getLeaf(), scope);
    }

    private static Expression lowerDeclaration(String source, String target, Diagnostics diagnostics) throws Exception {
        var fx = JavacFixture.compile(source);
        var scope = fx.scopeOfDeclaration(target).insideHandler(Set.of());

        return valueLowering(fx.javac, diagnostics).lower(scope.path().getLeaf(), scope);
    }

    private static Expression lowerAssignment(String source, Diagnostics diagnostics) throws Exception {
        var fx = JavacFixture.compile(source);
        var scope = fx.scopeOfAssignment().insideHandler(Set.of());

        return valueLowering(fx.javac, diagnostics).lower(scope.path().getLeaf(), scope);
    }

    private static Expression lowerCompoundAssignment(String source, Diagnostics diagnostics) throws Exception {
        var fx = JavacFixture.compile(source);
        var scope = fx.scopeOfCompoundAssignment().insideHandler(Set.of());

        return valueLowering(fx.javac, diagnostics).lower(scope.path().getLeaf(), scope);
    }

    private static Expression lower(String source, String target, Diagnostics diagnostics) throws Exception {
        var fx = JavacFixture.compile(source);
        var scope = fx.scopeOfInitializer(target).insideHandler(Set.of());

        return valueLowering(fx.javac, diagnostics).lower(scope.path().getLeaf(), scope);
    }


    private static ValueLowering valueLowering(Javac javac, Diagnostics diagnostics) {
        var literals = new LiteralLowering(javac, diagnostics);
        var constructors = new Constructors(javac);
        return new ValueLowering(javac, new VariableLowering(javac, literals, constructors, diagnostics), literals, diagnostics);
    }
}
