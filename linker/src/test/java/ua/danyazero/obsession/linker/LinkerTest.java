package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.linker.Blueprints.*;

public class LinkerTest {

    @Test
    void page_getsItsViewAndTheIdsOfEveryUnit() {
        var result = Linker.link("app.Home", source(
                component("app.Home", ref("app.Badge", 5, arg("label", lit("hi"))), ref("app.Counter", 6)),
                component("app.Badge", text(prop("label"))),
                stateful("app.Counter")));

        assertFalse(result.hasErrors());
        assertEquals("app.Home", result.root());
        assertEquals(List.of("app.Home", "app.Badge", "app.Counter"), List.copyOf(result.ids().keySet()));
        assertEquals(ComponentId.of("app.Counter"), result.idOf("app.Counter"));
        assertEquals(List.of("app.Home", "app.Counter"), List.copyOf(result.views().keySet()));
        assertNotNull(result.viewOf("app.Home"));
    }

    @Test
    void problemsOfEveryStage_areCollected_inTheOrderOfTheStages() {
        var result = Linker.link("app.Home", source(
                component("app.Home", ref("app.Gone", 1), ref("app.Badge", 2)),
                component("app.Badge", text(prop("label")))));

        assertEquals(
                List.of(ErrorCode.LINK_UNIT_MISSING, ErrorCode.LINK_INLINE_PROP_MISSING),
                result.problems().stream().map(Problem::code).toList());
        assertTrue(result.hasErrors());
    }

    @Test
    void rootThatDoesNotExist_isOneProblem_andNothingElse() {
        var result = Linker.link("app.Nope", source());

        assertEquals(1, result.problems().size());
        assertEquals(ErrorCode.LINK_UNIT_MISSING, result.problems().getFirst().code());
        assertTrue(result.ids().isEmpty());
        assertTrue(result.views().isEmpty());
    }

    @Test
    void cycleWithoutState_isReportedByTheLinker() {
        var result = Linker.link("app.A", source(
                component("app.A", ref("app.B", 1)),
                component("app.B", ref("app.A", 1))));

        assertEquals(List.of(ErrorCode.LINK_COMPONENT_CYCLE),
                result.problems().stream().map(Problem::code).toList());
    }

    @Test
    void brokenUnit_isReportedOnce_andTheRestIsStillLinked() {
        var result = Linker.link("app.Home", source(
                component("app.Home", ref("app.Bad", 1), ref("app.Counter", 2)),
                stateful("app.Counter")).broken("app.Bad", "unexpected tag"));

        assertEquals(List.of(ErrorCode.LINK_UNIT_FORMAT),
                result.problems().stream().map(Problem::code).toList());
        assertNotNull(result.viewOf("app.Counter"));
    }
}
