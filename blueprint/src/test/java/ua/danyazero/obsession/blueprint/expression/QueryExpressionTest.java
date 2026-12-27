package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.StatusFacet;
import ua.danyazero.obsession.blueprint.StatusOwner;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class QueryExpressionTest {

    @Test
    void data_isReactive_andCanBeNull() {
        var data = new QueryData("found", Position.NONE);

        assertEquals(Set.of("query:found#data"), data.reactiveRefs());
        assertFalse(data.isNeverNull());
    }

    @Test
    void refetch_readsNothing() {
        assertFalse(new QueryRefetch("found", Position.NONE).isReactive());
    }

    @Test
    void aQueryAndAHandlerWithTheSameName_haveDifferentStatuses() {
        var handler = new StatusRead(StatusOwner.handler("save"), StatusFacet.PENDING, Position.NONE);
        var query = new StatusRead(StatusOwner.query("save"), StatusFacet.PENDING, Position.NONE);

        assertEquals(Set.of("status:save"), handler.reactiveRefs());
        assertEquals(Set.of("query:save#status"), query.reactiveRefs());
    }
}
