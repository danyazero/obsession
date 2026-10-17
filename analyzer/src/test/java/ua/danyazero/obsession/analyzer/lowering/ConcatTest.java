package ua.danyazero.obsession.analyzer.lowering;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.ParenthesisExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class ConcatTest {

    private static final VariableExpression X = new VariableExpression("x", VariableKind.FIELD, Position.NONE);
    private static final VariableExpression Y = new VariableExpression("y", VariableKind.FIELD, Position.NONE);

    @Test
    void join_noPieces_returnsEmptyString() {
        assertEquals(text(""), Concat.join(List.of()));
    }

    @Test
    void join_singlePiece_returnsItUnchanged() {
        assertSame(X, Concat.join(X));
    }

    @Test
    void join_singleNumericLiteral_staysNumeric() {
        var one = new LiteralExpression(1, LiteralKind.INT, Position.NONE);

        assertSame(one, Concat.join(one));
    }

    @Test
    void join_singleCompoundPiece_isNotParenthesized() {
        var sum = add(X, Y);

        assertSame(sum, Concat.join(sum));
    }

    @Test
    void join_adjacentLiterals_areMerged() {
        assertEquals(text("ab"), Concat.join(text("a"), text("b")));
    }

    @Test
    void join_numericLiteral_isMergedAsText() {
        var one = new LiteralExpression(1, LiteralKind.INT, Position.NONE);

        assertEquals(text("a1"), Concat.join(text("a"), one));
        assertEquals(text("1a"), Concat.join(one, text("a")));
    }

    @Test
    void join_nullLiteral_isMergedAsNullText() {
        var nothing = new LiteralExpression(null, LiteralKind.NULL, Position.NONE);

        assertEquals(text("anull"), Concat.join(text("a"), nothing));
    }

    @Test
    void join_variableAndLiteral_chainsWithAdd() {
        assertEquals(add(X, text("a")), Concat.join(X, text("a")));
    }

    @Test
    void join_literalBetweenVariables_keepsOrder() {
        var expected = add(add(X, text("-")), Y);

        assertEquals(expected, Concat.join(X, text("-"), Y));
    }

    @Test
    void join_literalsAfterVariable_areMergedIntoOne() {
        var expected = add(X, text("ab"));

        assertEquals(expected, Concat.join(X, text("a"), text("b")));
    }

    @Test
    void join_literalsBeforeVariable_areMergedIntoOne() {
        var expected = add(text("ab"), X);

        assertEquals(expected, Concat.join(text("a"), text("b"), X));
    }

    @Test
    void join_literalsAroundVariable_areMergedPerSide() {
        var expected = add(add(text("ab"), X), text("cd"));

        assertEquals(expected, Concat.join(text("a"), text("b"), X, text("c"), text("d")));
    }

    @Test
    void join_variablesAreNotMergedAcrossEachOther() {
        var expected = add(add(add(X, text("a")), Y), text("b"));

        assertEquals(expected, Concat.join(X, text("a"), Y, text("b")));
    }

    @Test
    void join_compoundOperand_isParenthesized() {
        var sum = add(X, Y);
        var expected = add(text("a"), new ParenthesisExpression(sum));

        assertEquals(expected, Concat.join(text("a"), sum));
    }

    @Test
    void join_conditionOperand_isParenthesized() {
        var condition = new ConditionExpression(X, text("a"), text("b"), Position.NONE);
        var expected = add(text("a"), new ParenthesisExpression(condition));

        assertEquals(expected, Concat.join(text("a"), condition));
    }

    @Test
    void join_firstCompoundPiece_isParenthesized() {
        var sum = add(X, Y);
        var expected = add(new ParenthesisExpression(sum), text("a"));

        assertEquals(expected, Concat.join(sum, text("a")));
    }

    @Test
    void join_alreadyParenthesizedPiece_isNotWrappedTwice() {
        var grouped = new ParenthesisExpression(add(X, Y));

        assertEquals(add(text("a"), grouped), Concat.join(text("a"), grouped));
    }

    @Test
    void join_leadingEmptyString_forcesStringConcatenation() {
        var expected = add(add(text(""), X), Y);

        assertEquals(expected, Concat.join(text(""), X, Y));
    }

    @Test
    void join_leadingEmptyString_disappearsIntoFollowingLiteral() {
        assertEquals(add(text("px"), X), Concat.join(text(""), text("px"), X));
    }

    @Test
    void join_acceptsListAndVarargsEquivalently() {
        assertEquals(Concat.join(List.of(X, text("a"), Y)), Concat.join(X, text("a"), Y));
    }

    private static LiteralExpression text(String value) {
        return new LiteralExpression(value, LiteralKind.STRING, Position.NONE);
    }

    private static BinaryExpression add(Expression left, Expression right) {
        return new BinaryExpression(left, BinaryOperator.ADD, right, Position.NONE);
    }
}
