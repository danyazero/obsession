package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import ua.danyazero.obsession.blueprint.NumericType;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;

import static org.junit.jupiter.api.Assertions.assertThrows;

class ArithmeticResultTest {

    @ParameterizedTest
    @EnumSource(value = NumericType.class, names = {"LONG", "DOUBLE"})
    void result_ofAnOperatorThatTheBrowserComputesLikeJava_isRejected(NumericType type) {
        var value = new VariableExpression("a", VariableKind.STATE, Position.NONE);

        assertThrows(IllegalArgumentException.class, () -> new ArithmeticResult(type, value));
    }
}
