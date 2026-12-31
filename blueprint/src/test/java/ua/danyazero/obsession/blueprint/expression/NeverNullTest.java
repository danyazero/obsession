package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.NumericType;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.StandardFunction;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

class NeverNullTest {

    private static final Position AT = Position.NONE;
    private static final Expression NAME = new VariableExpression("name", VariableKind.STATE, AT);
    private static final Expression TASK = new VariableExpression("task", VariableKind.LOOP_ITEM, AT);
    private static final Expression TEXT = new LiteralExpression("a", LiteralKind.STRING, AT);

    static List<Arguments> values = List.of(
            argumentSet("a literal", TEXT, true),
            argumentSet("the null literal", new LiteralExpression(null, LiteralKind.NULL, AT), false),
            argumentSet("a state", NAME, false),
            argumentSet("a local", new VariableExpression("x", VariableKind.LOCAL, AT), false),
            argumentSet("an event", new VariableExpression("e", VariableKind.EVENT, AT), true),
            argumentSet("the value of a row", new RefRead(TASK, RefFacet.VALUE, AT), true),
            argumentSet("the place of a whole row", new ItemPlace(TASK, List.of(), AT), true),
            argumentSet("the place of a component of a row", new ItemPlace(TASK, List.of("title"), AT), false),
            argumentSet("a component of a record", new MemberExpression("title", new RefRead(TASK, RefFacet.VALUE, AT), AT), false),
            argumentSet("a concatenation", new BinaryExpression(NAME, BinaryOperator.ADD, TEXT, AT), true),
            argumentSet("a standard call", new StandardCall(StandardFunction.STRING_TRIM, List.of(NAME), AT), true),
            argumentSet("a condition of two literals", new ConditionExpression(NAME, TEXT, TEXT, AT), true),
            argumentSet("a condition with a state", new ConditionExpression(NAME, TEXT, NAME, AT), false),
            argumentSet("a literal in parentheses", new ParenthesisExpression(TEXT), true),
            argumentSet("an int result", new ArithmeticResult(NumericType.INT, new BinaryExpression(NAME, BinaryOperator.ADD, NAME, AT)), true),
            argumentSet("a numeric cast", new NumericCast(NumericType.DOUBLE, NumericType.INT, NAME, AT), true),
            argumentSet("a state in parentheses", new ParenthesisExpression(NAME), false),
            argumentSet("a list as a List", new ListSnapshot(NAME, AT), true),
            argumentSet("a checked value", new NonNull(NAME), true)
    );

    @Test
    void unchecked_isTheValueWithoutItsCheck() {
        assertEquals(NAME, new NonNull(NAME).unchecked());
        assertEquals(NAME, NAME.unchecked());
    }

    @ParameterizedTest
    @FieldSource("values")
    void value_isNeverNull_onlyIfItsKindCannotBeNull(Expression value, boolean isNeverNull) {
        assertEquals(isNeverNull, value.isNeverNull());
    }
}
