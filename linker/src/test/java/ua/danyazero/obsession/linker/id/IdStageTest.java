package ua.danyazero.obsession.linker.id;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.Hash;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.linker.closure.Closure;
import ua.danyazero.obsession.linker.closure.ClosureStage;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.blueprint.Position.NONE;
import static ua.danyazero.obsession.linker.Blueprints.*;

public class IdStageTest {

    private final Diagnostics diagnostics = new Diagnostics();

    @Test
    void everyUnitGetsItsId_inClosureOrder() {
        var closure = closureOf("app.Home",
                component("app.Home", ref("app.Header", 1)),
                component("app.Header"));

        var ids = IdStage.of(closure, diagnostics);

        assertEquals(List.of("app.Home", "app.Header"), List.copyOf(ids.byName().keySet()));
        assertEquals(Hash.id("app.Home"), ids.of("app.Home"));
        assertEquals(Hash.id("app.Header"), ids.of("app.Header"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void unknownName_hasNoId() {
        var ids = IdStage.of(closureOf("app.Home", component("app.Home")), diagnostics);

        assertNull(ids.of("app.Other"));
        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void sameIdForTwoClasses_isReportedWithBothNames() {
        var closure = closureOf("app.A",
                component("app.A", ref("app.B", 1)),
                component("app.B"));

        var ids = IdStage.of(closure, name -> "xxxxxx", diagnostics);

        assertEquals(List.of(ErrorCode.LINK_ID_COLLISION), codes());
        var problem = diagnostics.problems().getFirst();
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

        var ids = IdStage.of(closure, name -> "xxxxxx", diagnostics);

        assertEquals(List.of(ErrorCode.LINK_ID_COLLISION, ErrorCode.LINK_ID_COLLISION), codes());
        assertEquals(List.of("app.B", "app.C"), diagnostics.problems().stream().map(it -> it.args().get(1)).toList());
        assertTrue(diagnostics.problems().stream().allMatch(it -> it.args().get(0).equals("app.A")));
    }

    @Test
    void differentIds_giveNoProblem() {
        var closure = closureOf("app.A",
                component("app.A", ref("app.B", 1)),
                component("app.B"));

        var ids = IdStage.of(closure, name -> Map.of("app.A", "aaaaaa", "app.B", "bbbbbb").get(name), diagnostics);

        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void emptyClosure_hasNoIds() {
        var ids = IdStage.of(closureOf("app.Gone"), diagnostics);

        assertTrue(ids.byName().isEmpty());
        assertEquals(List.of(), diagnostics.problems());
    }

    private static Closure closureOf(String root, Unit... units) {
        return ClosureStage.of(root, source(units), new Diagnostics());
    }

    private List<ErrorCode> codes() {
        return diagnostics.problems().stream().map(Problem::code).toList();
    }
}
