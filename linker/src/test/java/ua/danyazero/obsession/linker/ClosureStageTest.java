package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.linker.Blueprints.*;

public class ClosureStageTest {

    @Test
    void componentWithoutReferences_isItsOwnClosure() {
        var closure = ClosureStage.of("app.Home", source(component("app.Home")));

        assertEquals(List.of("app.Home"), names(closure));
        assertFalse(closure.hasErrors());
    }

    @Test
    void children_followTheRootInSourceOrder() {
        var closure = ClosureStage.of("app.Home", source(
                component("app.Home", ref("app.Header", 3), ref("app.Footer", 4)),
                component("app.Header"),
                component("app.Footer")));

        assertEquals(List.of("app.Home", "app.Header", "app.Footer"), names(closure));
    }

    @Test
    void sharedChild_isCollectedOnce_atTheFirstVisit() {
        var closure = ClosureStage.of("app.A", source(
                component("app.A", ref("app.B", 1), ref("app.C", 2)),
                component("app.B", ref("app.D", 1)),
                component("app.C", ref("app.D", 1)),
                component("app.D")));

        assertEquals(List.of("app.A", "app.B", "app.D", "app.C"), names(closure));
    }

    @Test
    void referenceDeepInTheTree_isFound() {
        var branch = new ConditionExpression(
                new LiteralExpression(true, LiteralKind.BOOLEAN, at(1)),
                div(div(ref("app.Deep", 9))),
                new LiteralExpression(null, LiteralKind.NULL, at(1)),
                at(1));

        var closure = ClosureStage.of("app.Home", source(withView("app.Home", branch), component("app.Deep")));

        assertEquals(List.of("app.Home", "app.Deep"), names(closure));
    }

    @Test
    void cycle_terminates_andIsNotAnErrorHere() {
        var closure = ClosureStage.of("app.A", source(
                component("app.A", ref("app.B", 1)),
                component("app.B", ref("app.A", 1))));

        assertEquals(List.of("app.A", "app.B"), names(closure));
        assertFalse(closure.hasErrors());
    }

    @Test
    void selfReference_terminates() {
        var closure = ClosureStage.of("app.Tree", source(component("app.Tree", ref("app.Tree", 5))));

        assertEquals(List.of("app.Tree"), names(closure));
    }

    @Test
    void missingRoot_isReported_withoutATrail() {
        var closure = ClosureStage.of("app.Home", source());

        assertTrue(closure.units().isEmpty());
        var problem = closure.problems().getFirst();
        assertEquals(ErrorCode.LINK_UNIT_MISSING, problem.code());
        assertEquals(List.of("app.Home"), problem.args());
        assertTrue(problem.trail().isEmpty());
    }

    @Test
    void missingChild_isReportedAtTheReference_andTheRestStillLinks() {
        var closure = ClosureStage.of("app.Home", source(
                component("app.Home", ref("app.Gone", 7), ref("app.Footer", 8)),
                component("app.Footer")));

        assertEquals(List.of("app.Home", "app.Footer"), names(closure));
        assertEquals(1, closure.problems().size());

        var problem = closure.problems().getFirst();
        assertEquals(ErrorCode.LINK_UNIT_MISSING, problem.code());
        assertEquals(List.of("app.Gone"), problem.args());
        assertEquals(List.of(new Frame("app.Home", "Home.java", at(7))), problem.trail());
    }

    @Test
    void missingUnit_isReportedAtEveryReference() {
        var closure = ClosureStage.of("app.Home", source(
                component("app.Home", ref("app.Gone", 3), ref("app.Gone", 4), ref("app.Mid", 5)),
                component("app.Mid", ref("app.Gone", 6))));

        var lines = closure.problems().stream().map(it -> it.trail().getFirst().position().line()).toList();
        assertEquals(List.of(3L, 4L, 6L), lines);
    }

    @Test
    void brokenChild_isReportedWithTheReason() {
        var closure = ClosureStage.of("app.Home", source(component("app.Home", ref("app.Old", 2)))
                .broken("app.Old", "the format is 99"));

        var problem = closure.problems().getFirst();
        assertEquals(ErrorCode.LINK_UNIT_FORMAT, problem.code());
        assertEquals(List.of("app.Old", "the format is 99"), problem.args());
        assertEquals("app.Home", problem.trail().getFirst().unit());
    }

    @Test
    void brokenOrMissingChild_isNotWalkedInto() {
        var closure = ClosureStage.of("app.Home", source(
                component("app.Home", ref("app.Old", 2)),
                component("app.Hidden")).broken("app.Old", "damaged"));

        assertEquals(List.of("app.Home"), names(closure));
    }

    @Test
    void longChain_doesNotOverflowTheStack() {
        var units = new Unit[2000];
        for (int i = 0; i < units.length; i++)
            units[i] = i == units.length - 1 ? component("app.C" + i) : component("app.C" + i, ref("app.C" + (i + 1), 1));

        var closure = ClosureStage.of("app.C0", source(units));

        assertEquals(2000, closure.units().size());
    }

    private static List<String> names(Closure closure) {
        return List.copyOf(closure.units().keySet());
    }
}
