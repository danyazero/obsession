package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.StandardFunction;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class StandardCallTest {

    private static final VariableExpression NAME = new VariableExpression("name", VariableKind.STATE, Position.NONE);
    private static final VariableExpression QUERY = new VariableExpression("query", VariableKind.STATE, Position.NONE);

    @Test
    void call_withAnotherNumberOfArgumentsThanItsFunctionTakes_cannotBeMade() {
        assertThrows(IllegalArgumentException.class, () -> new StandardCall(StandardFunction.STRING_LENGTH, List.of(), Position.NONE));
        assertThrows(IllegalArgumentException.class, () -> new StandardCall(StandardFunction.STRING_CONTAINS, List.of(NAME), Position.NONE));
    }

    @Test
    void call_keepsACopyOfItsArguments() {
        var arguments = new ArrayList<Expression>(List.of(NAME, QUERY));
        var call = new StandardCall(StandardFunction.STRING_EQUALS, arguments, Position.NONE);
        arguments.clear();

        assertEquals(List.of(NAME, QUERY), call.arguments());
    }

    @Test
    void call_dependsOnTheValuesOfAllItsArguments() {
        var call = new StandardCall(StandardFunction.STRING_CONTAINS, List.of(NAME, QUERY), Position.NONE);

        assertEquals(Set.of("state:name", "state:query"), call.reactiveRefs());
    }
}
