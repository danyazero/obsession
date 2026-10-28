package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.blueprint.Position.NONE;
import static ua.danyazero.obsession.linker.Blueprints.*;

public class IdStageTest {

    @Test
    void everyUnitGetsItsId_inClosureOrder() {
        var closure = closureOf("app.Home",
                component("app.Home", ref("app.Header", 1)),
                component("app.Header"));

        var ids = IdStage.of(closure);

        assertEquals(List.of("app.Home", "app.Header"), List.copyOf(ids.byName().keySet()));
        assertEquals(ComponentId.of("app.Home"), ids.of("app.Home"));
        assertEquals(ComponentId.of("app.Header"), ids.of("app.Header"));
        assertFalse(ids.hasErrors());
    }

    @Test
    void unknownName_hasNoId() {
        var ids = IdStage.of(closureOf("app.Home", component("app.Home")));

        assertNull(ids.of("app.Other"));
    }

    @Test
    void sameIdForTwoClasses_isReportedWithBothNames() {
        var closure = closureOf("app.A",
                component("app.A", ref("app.B", 1)),
                component("app.B"));

        var ids = IdStage.of(closure, name -> "xxxxxx");

        assertEquals(1, ids.problems().size());
        var problem = ids.problems().getFirst();
        assertEquals(ErrorCode.LINK_ID_COLLISION, problem.code());
        assertEquals(List.of("app.A", "app.B", "xxxxxx"), problem.args());
        assertEquals(List.of(new Frame("app.A", "A.java", NONE), new Frame("app.B", "B.java", NONE)), problem.trail());
    }

    @Test
    void threeClassesWithOneId_giveTwoProblems_eachAgainstTheFirst() {
        var closure = closureOf("app.A",
                component("app.A", ref("app.B", 1), ref("app.C", 2)),
                component("app.B"),
                component("app.C"));

        var ids = IdStage.of(closure, name -> "xxxxxx");

        assertEquals(List.of("app.B", "app.C"), ids.problems().stream().map(it -> it.args().get(1)).toList());
        assertTrue(ids.problems().stream().allMatch(it -> it.args().get(0).equals("app.A")));
    }

    @Test
    void differentIds_giveNoProblem() {
        var closure = closureOf("app.A",
                component("app.A", ref("app.B", 1)),
                component("app.B"));

        var ids = IdStage.of(closure, name -> Map.of("app.A", "aaaaaa", "app.B", "bbbbbb").get(name));

        assertFalse(ids.hasErrors());
    }

    @Test
    void emptyClosure_hasNoIds() {
        var ids = IdStage.of(closureOf("app.Gone"));

        assertTrue(ids.byName().isEmpty());
        assertFalse(ids.hasErrors());
    }

    private static Closure closureOf(String root, Unit... units) {
        return ClosureStage.of(root, source(units));
    }
}
