package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class VariableExpressionTest {

    @ParameterizedTest
    @CsvSource({
            "STATE,         state:x,     true",
            "PROP,          prop:x,      false",
            "REACTIVE_PROP, prop:x,      true",
            "BOUND,         bound:x,     true",
            "FIELD,         field:x,     false",
            "LOCAL,         parameter:x, false",
            "EVENT,         event:x,     false",
            "LOOP_ITEM,     item:x,      false",
            "DERIVED,       local:x,     true",
    })
    void eachKindOfVariable_hasItsOwnRef_andOnlyAReactiveOneDependsOnIt(VariableKind kind, String ref, boolean reactive) {
        var variable = new VariableExpression("x", kind, Position.NONE);

        assertEquals(ref, variable.ref());
        assertEquals(reactive ? Set.of(ref) : Set.of(), variable.reactiveRefs());
    }
}
