package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.VariableTree;
import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.expression.ArithmeticResult;
import ua.danyazero.obsession.blueprint.expression.AssignmentExpression;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.UnaryExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;

class PositionTest {
    private final Diagnostics diagnostics = mock(Diagnostics.class);

    @Test
    void literal_pointsAtItself() throws Exception {
        var literal = assertInstanceOf(LiteralExpression.class, lower("1"));

        assertEquals(at(3, 13), literal.position());
    }

    @Test
    void variable_pointsAtItself() throws Exception {
        var variable = assertInstanceOf(VariableExpression.class, lower("count"));

        assertEquals(at(3, 13), variable.position());
    }

    @Test
    void binary_pointsAtLeftOperand_andOperandsKeepOwnPositions() throws Exception {
        var binary = assertInstanceOf(BinaryExpression.class, assertInstanceOf(ArithmeticResult.class, lower("count + 1")).value());

        assertEquals(at(3, 13), binary.position());
        assertEquals(at(3, 13), binary.left().position());
        assertEquals(at(3, 21), binary.right().position());
    }

    @Test
    void unary_pointsAtItself_notAtOperand() throws Exception {
        var unary = assertInstanceOf(UnaryExpression.class, assertInstanceOf(ArithmeticResult.class, lower("-count")).value());

        assertEquals(at(3, 13), unary.position());
        assertEquals(at(3, 14), unary.operand().position());
    }

    @Test
    void increment_pointsAtItself_notAtOperand() throws Exception {
        var prefix = assertInstanceOf(UnaryExpression.class, assertInstanceOf(ArithmeticResult.class, lower("++count")).value());

        assertEquals(at(3, 13), prefix.position());
        assertEquals(at(3, 15), prefix.operand().position());
    }

    @Test
    void assignment_pointsAtTarget_andValueKeepsOwnPosition() throws Exception {
        var assignment = assertInstanceOf(AssignmentExpression.class, lower("count = 1"));

        assertEquals(at(3, 13), assignment.position());
        assertEquals(at(3, 13), assignment.over().position());
        assertEquals(at(3, 21), assignment.expression().position());
    }

    @Test
    void positionOnSecondLine_countsLines() throws Exception {
        var fx = JavacFixture.compile("""
                class T {
                    int count;
                    int y =
                        count;
                }
                """);
        var scope = fx.scopeOfDeclaration("y");
        var initializer = ((VariableTree) scope.path().getLeaf()).getInitializer();

        var result = values(fx).lower(initializer, scope);

        assertEquals(at(4, 9), result.position());
    }

    private Expression lower(String initializer) throws Exception {
        var fx = JavacFixture.compile("""
                class T {
                    int count;
                    int y = %s;
                }
                """.formatted(initializer));
        var scope = fx.scopeOfDeclaration("y").insideHandler(Set.of());
        var tree = ((VariableTree) scope.path().getLeaf()).getInitializer();

        return values(fx).lower(tree, scope);
    }

    private ValueLowering values(JavacFixture fx) {
        var literals = new LiteralLowering(fx.javac, diagnostics);
        var variables = new VariableLowering(fx.javac, literals, new Constructors(fx.javac), diagnostics);

        return new ValueLowering(fx.javac, variables, literals, diagnostics);
    }

    private static Position at(int line, int column) {
        return new Position(line, column);
    }
}
