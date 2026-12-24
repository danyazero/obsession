package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import static org.junit.jupiter.api.Assertions.*;

class LiteralExpressionTest {

    @ParameterizedTest
    @EnumSource(PrimitiveKind.class)
    void defaultOfAPrimitive_isTheDefaultOfJava(PrimitiveKind kind) {
        var expected = switch (kind) {
            case BOOLEAN -> new LiteralExpression(false, LiteralKind.BOOLEAN, Position.NONE);
            case CHAR -> new LiteralExpression("\0", LiteralKind.CHAR, Position.NONE);
            case BYTE, SHORT, INT, LONG, FLOAT, DOUBLE -> new LiteralExpression(0, LiteralKind.INT, Position.NONE);
        };

        assertEquals(expected, LiteralExpression.defaultOf(new TypeRef.Primitive(kind)));
    }

    @Test
    void defaultOfAnObjectAndOfAnArray_isNull() {
        assertTrue(LiteralExpression.isNull(LiteralExpression.defaultOf(TypeRef.OBJECT)));
        assertTrue(LiteralExpression.isNull(LiteralExpression.defaultOf(new TypeRef.Array(TypeRef.OBJECT))));
    }

    @Test
    void typeThatAFieldCannotHave_isRejected() {
        assertThrows(IllegalArgumentException.class, () -> LiteralExpression.defaultOf(new TypeRef.Null()));
    }
}
