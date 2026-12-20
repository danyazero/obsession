package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.VariableKind;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class ItemPlaceTest {

    private static final Position AT = new Position(3, 7);
    private static final VariableExpression ITEM = new VariableExpression("task", VariableKind.LOOP_ITEM, Position.NONE);
    private static final VariableExpression PROP = new VariableExpression("task", VariableKind.REACTIVE_PROP, Position.NONE);

    @Test
    void read_isTheValueOfTheItem_thenEachComponentOfThePath() {
        var value = new RefRead(ITEM, RefFacet.VALUE, AT);
        var meta = new MemberExpression("meta", value, AT);

        assertEquals(new MemberExpression("note", meta, AT), new ItemPlace(ITEM, List.of("meta", "note"), AT).read());
        assertEquals(value, new ItemPlace(ITEM, List.of(), AT).read());
    }

    @Test
    void place_dependsOnTheValueOfItsItem_asItsRead() {
        assertEquals(Set.of("item:task#value"), new ItemPlace(ITEM, List.of("title"), AT).reactiveRefs());
        assertEquals(Set.of("prop:task#value"), new ItemPlace(PROP, List.of("title"), AT).reactiveRefs());
    }

    @Test
    void path_isACopy() {
        var path = new ArrayList<>(List.of("title"));
        var place = new ItemPlace(ITEM, path, AT);
        path.add("more");

        assertEquals(List.of("title"), place.path());
    }
}
