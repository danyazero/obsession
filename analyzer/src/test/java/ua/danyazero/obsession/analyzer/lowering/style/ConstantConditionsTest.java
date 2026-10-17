package ua.danyazero.obsession.analyzer.lowering.style;

import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.UnaryOperator;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.EnumConstantExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.ParenthesisExpression;
import ua.danyazero.obsession.blueprint.expression.UnaryExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConstantConditionsTest {

    private static final Expression TRUE = bool(true);
    private static final Expression FALSE = bool(false);
    private static final Expression UNKNOWN = new VariableExpression("flag", VariableKind.STATE, Position.NONE);

    private static final Expression WHEN_TRUE = new LiteralExpression("a", LiteralKind.STRING, Position.NONE);
    private static final Expression WHEN_FALSE = new LiteralExpression("b", LiteralKind.STRING, Position.NONE);

    private static final EnumConstantExpression RED = new EnumConstantExpression("demo.Color", "RED", Position.NONE);
    private static final EnumConstantExpression BLUE = new EnumConstantExpression("demo.Color", "BLUE", Position.NONE);

    @Test
    void choose_trueLiteral_returnsWhenTrue() {
        assertSame(WHEN_TRUE, ConstantConditions.choose(TRUE, WHEN_TRUE, WHEN_FALSE));
    }

    @Test
    void choose_falseLiteral_returnsWhenFalse() {
        assertSame(WHEN_FALSE, ConstantConditions.choose(FALSE, WHEN_TRUE, WHEN_FALSE));
    }

    @Test
    void choose_unknownCondition_buildsConditionExpression() {
        var result = ConstantConditions.choose(UNKNOWN, WHEN_TRUE, WHEN_FALSE);

        assertEquals(new ConditionExpression(UNKNOWN, WHEN_TRUE, WHEN_FALSE, Position.NONE), result);
    }

    @Test
    void choose_foldsConstantCondition_inParentheses() {
        assertSame(WHEN_TRUE, ConstantConditions.choose(new ParenthesisExpression(TRUE), WHEN_TRUE, WHEN_FALSE));
    }

    @Test
    void isConstant_booleanLiterals_areConstant() {
        assertTrue(ConstantConditions.isConstant(TRUE));
        assertTrue(ConstantConditions.isConstant(FALSE));
    }

    @Test
    void isConstant_variable_isNotConstant() {
        assertFalse(ConstantConditions.isConstant(UNKNOWN));
    }

    @Test
    void isConstant_nonBooleanLiteral_isNotConstant() {
        assertFalse(ConstantConditions.isConstant(new LiteralExpression(1, LiteralKind.INT, Position.NONE)));
        assertFalse(ConstantConditions.isConstant(new LiteralExpression(null, LiteralKind.NULL, Position.NONE)));
    }

    @Test
    void parenthesis_isTransparent() {
        assertTrue(ConstantConditions.isConstant(new ParenthesisExpression(FALSE)));
        assertFalse(ConstantConditions.isConstant(new ParenthesisExpression(UNKNOWN)));
    }

    @Test
    void not_invertsConstant() {
        assertSame(WHEN_FALSE, ConstantConditions.choose(not(TRUE), WHEN_TRUE, WHEN_FALSE));
        assertSame(WHEN_TRUE, ConstantConditions.choose(not(FALSE), WHEN_TRUE, WHEN_FALSE));
    }

    @Test
    void not_unknown_staysUnknown() {
        assertFalse(ConstantConditions.isConstant(not(UNKNOWN)));
    }

    @Test
    void otherUnaryOperators_areNotConstant() {
        var negated = new UnaryExpression(UnaryOperator.NEGATE, TRUE, Position.NONE);

        assertFalse(ConstantConditions.isConstant(negated));
    }

    @Test
    void and_constantOperands() {
        assertSame(WHEN_TRUE, ConstantConditions.choose(binary(TRUE, BinaryOperator.AND, TRUE), WHEN_TRUE, WHEN_FALSE));
        assertSame(WHEN_FALSE, ConstantConditions.choose(binary(TRUE, BinaryOperator.AND, FALSE), WHEN_TRUE, WHEN_FALSE));
    }

    @Test
    void and_falseShortCircuitsUnknown() {
        assertSame(WHEN_FALSE, ConstantConditions.choose(binary(FALSE, BinaryOperator.AND, UNKNOWN), WHEN_TRUE, WHEN_FALSE));
        assertSame(WHEN_FALSE, ConstantConditions.choose(binary(UNKNOWN, BinaryOperator.AND, FALSE), WHEN_TRUE, WHEN_FALSE));
    }

    @Test
    void and_trueWithUnknown_isUnknown() {
        assertFalse(ConstantConditions.isConstant(binary(TRUE, BinaryOperator.AND, UNKNOWN)));
        assertFalse(ConstantConditions.isConstant(binary(UNKNOWN, BinaryOperator.AND, TRUE)));
    }

    @Test
    void or_constantOperands() {
        assertSame(WHEN_FALSE, ConstantConditions.choose(binary(FALSE, BinaryOperator.OR, FALSE), WHEN_TRUE, WHEN_FALSE));
        assertSame(WHEN_TRUE, ConstantConditions.choose(binary(FALSE, BinaryOperator.OR, TRUE), WHEN_TRUE, WHEN_FALSE));
    }

    @Test
    void or_trueShortCircuitsUnknown() {
        assertSame(WHEN_TRUE, ConstantConditions.choose(binary(TRUE, BinaryOperator.OR, UNKNOWN), WHEN_TRUE, WHEN_FALSE));
        assertSame(WHEN_TRUE, ConstantConditions.choose(binary(UNKNOWN, BinaryOperator.OR, TRUE), WHEN_TRUE, WHEN_FALSE));
    }

    @Test
    void or_falseWithUnknown_isUnknown() {
        assertFalse(ConstantConditions.isConstant(binary(FALSE, BinaryOperator.OR, UNKNOWN)));
        assertFalse(ConstantConditions.isConstant(binary(UNKNOWN, BinaryOperator.OR, FALSE)));
    }

    @Test
    void equal_sameEnumConstants_isTrue() {
        var condition = binary(RED, BinaryOperator.EQUAL, new EnumConstantExpression("demo.Color", "RED", Position.NONE));

        assertSame(WHEN_TRUE, ConstantConditions.choose(condition, WHEN_TRUE, WHEN_FALSE));
    }

    @Test
    void equal_differentEnumConstants_isFalse() {
        assertSame(WHEN_FALSE, ConstantConditions.choose(binary(RED, BinaryOperator.EQUAL, BLUE), WHEN_TRUE, WHEN_FALSE));
    }

    @Test
    void notEqual_enumConstants_isInverted() {
        assertSame(WHEN_TRUE, ConstantConditions.choose(binary(RED, BinaryOperator.NOT_EQUAL, BLUE), WHEN_TRUE, WHEN_FALSE));
        assertSame(WHEN_FALSE, ConstantConditions.choose(binary(RED, BinaryOperator.NOT_EQUAL, RED), WHEN_TRUE, WHEN_FALSE));
    }

    @Test
    void equal_booleanLiterals() {
        assertSame(WHEN_TRUE, ConstantConditions.choose(binary(TRUE, BinaryOperator.EQUAL, TRUE), WHEN_TRUE, WHEN_FALSE));
        assertSame(WHEN_FALSE, ConstantConditions.choose(binary(TRUE, BinaryOperator.EQUAL, FALSE), WHEN_TRUE, WHEN_FALSE));
    }

    @Test
    void notEqual_booleanLiterals() {
        assertSame(WHEN_TRUE, ConstantConditions.choose(binary(TRUE, BinaryOperator.NOT_EQUAL, FALSE), WHEN_TRUE, WHEN_FALSE));
        assertSame(WHEN_FALSE, ConstantConditions.choose(binary(FALSE, BinaryOperator.NOT_EQUAL, FALSE), WHEN_TRUE, WHEN_FALSE));
    }

    @Test
    void equal_withUnknownOperand_isUnknown() {
        assertFalse(ConstantConditions.isConstant(binary(UNKNOWN, BinaryOperator.EQUAL, RED)));
        assertFalse(ConstantConditions.isConstant(binary(RED, BinaryOperator.EQUAL, UNKNOWN)));
        assertFalse(ConstantConditions.isConstant(binary(UNKNOWN, BinaryOperator.NOT_EQUAL, TRUE)));
    }

    @Test
    void equal_nonBooleanLiterals_isUnknown() {
        var one = new LiteralExpression(1, LiteralKind.INT, Position.NONE);

        assertFalse(ConstantConditions.isConstant(binary(one, BinaryOperator.EQUAL, one)));
    }

    @Test
    void equal_enumAgainstBooleanLiteral_isUnknown() {
        assertFalse(ConstantConditions.isConstant(binary(RED, BinaryOperator.EQUAL, TRUE)));
    }

    @Test
    void arithmeticAndRelationalOperators_areUnknown() {
        for (var operator : new BinaryOperator[]{
                BinaryOperator.ADD, BinaryOperator.GREATER, BinaryOperator.LESS_EQUAL}) {
            assertFalse(ConstantConditions.isConstant(binary(TRUE, operator, TRUE)), operator.name());
        }
    }

    @Test
    void nestedExpression_isFolded() {
        var condition = binary(
                not(new ParenthesisExpression(binary(RED, BinaryOperator.EQUAL, BLUE))),
                BinaryOperator.AND,
                new ParenthesisExpression(binary(FALSE, BinaryOperator.OR, TRUE)));

        assertSame(WHEN_TRUE, ConstantConditions.choose(condition, WHEN_TRUE, WHEN_FALSE));
    }

    private static LiteralExpression bool(boolean value) {
        return new LiteralExpression(value, LiteralKind.BOOLEAN, Position.NONE);
    }

    private static UnaryExpression not(Expression operand) {
        return new UnaryExpression(UnaryOperator.NOT, operand, Position.NONE);
    }

    private static BinaryExpression binary(Expression left, BinaryOperator operator, Expression right) {
        return new BinaryExpression(left, operator, right, Position.NONE);
    }

}
