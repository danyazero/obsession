package ua.danyazero.obsession.blueprint;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class QueryFieldTest {

    private static final RunArgument TEXT = new RunArgument("text", new VariableExpression("text", VariableKind.STATE, Position.NONE));

    private static QueryField query(List<RunArgument> arguments, int debounceMillis) {
        return new QueryField("found", TypeRef.declared("java.lang", "String"), "found", List.of("app.TaskService"), arguments, debounceMillis, null);
    }

    @Test
    void hasEachArgumentOnce() {
        assertThrows(IllegalArgumentException.class, () -> query(List.of(TEXT, TEXT), 0));
    }

    @Test
    void hasADebounceThatIsNotNegative() {
        assertThrows(IllegalArgumentException.class, () -> query(List.of(TEXT), -1));
        assertDoesNotThrow(() -> query(List.of(TEXT), 0));
    }

    @Test
    void keepsACopyOfItsArguments() {
        var arguments = new ArrayList<>(List.of(TEXT));
        var query = query(arguments, 300);

        arguments.clear();

        assertEquals(List.of(TEXT), query.arguments());
    }
}
