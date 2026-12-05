package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Frame;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.linker.closure.ClosureStage;
import ua.danyazero.obsession.linker.diagnostics.Diagnostics;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.linker.Blueprints.*;

public class CycleStageTest {

    private final Diagnostics diagnostics = new Diagnostics();

    @Test
    void cycle_isReportedWithThePath_andTheUsesFromTheInnermost() {
        assertFalse(check("app.A",
                component("app.A", ref("app.B", 5)),
                component("app.B", ref("app.A", 6))));

        var problem = diagnostics.problems().getFirst();
        assertEquals(ErrorCode.LINK_COMPONENT_CYCLE, problem.code());
        assertEquals(List.of("app.A", "app.A -> app.B -> app.A"), problem.args());
        assertEquals(List.of(new Frame("app.B", "B.java", at(6)), new Frame("app.A", "A.java", at(5))), problem.trail());
    }

    @Test
    void cycleThroughAComponentWithState_isReported() {
        assertFalse(check("app.Home",
                stateful("app.Home", ref("app.Wrapper", 1)),
                component("app.Wrapper", ref("app.Home", 2))));

        assertEquals(List.of("app.Home", "app.Home -> app.Wrapper -> app.Home"), diagnostics.problems().getFirst().args());
    }

    @Test
    void componentThatContainsItself_inACondition_orInTheContentOfASlot_isReported() {
        assertFalse(check("app.Tree", stateful("app.Tree",
                new ConditionExpression(lit("x"), ref("app.Tree", 3), lit("y"), at(3)),
                ref("app.Panel", 4, arg("body", ref("app.Tree", 4)))), component("app.Panel", slot("body"))));

        assertEquals(List.of(ErrorCode.LINK_COMPONENT_CYCLE), codes());
        assertEquals(List.of("app.Tree", "app.Tree -> app.Tree"), diagnostics.problems().getFirst().args());
    }

    @Test
    void cycleAfterAnEntryPath_showsOnlyTheCycle() {
        assertFalse(check("app.Home",
                component("app.Home", ref("app.A", 1)),
                component("app.A", ref("app.B", 1)),
                component("app.B", ref("app.A", 1))));

        assertEquals(List.of(ErrorCode.LINK_COMPONENT_CYCLE), codes());
        assertEquals("app.A -> app.B -> app.A", diagnostics.problems().getFirst().args().get(1));
    }

    @Test
    void componentThatTwoComponentsUse_isNotACycle() {
        assertTrue(check("app.Home",
                component("app.Home", ref("app.A", 1), ref("app.B", 2), ref("app.A", 3)),
                component("app.A", ref("app.Icon", 1)),
                component("app.B", ref("app.Icon", 1)),
                stateful("app.Icon")));

        assertEquals(List.of(), diagnostics.problems());
    }

    @Test
    void componentThatUsesTwoCheckedComponents_isNotACycle() {
        assertTrue(check("app.Page",
                component("app.Page", ref("app.Composer", 1), ref("app.Avatar", 2), ref("app.Comment", 3)),
                component("app.Composer", ref("app.TextField", 1)),
                component("app.Comment", ref("app.Composer", 1), ref("app.Avatar", 2)),
                component("app.Avatar", ref("app.TextField", 1)),
                stateful("app.TextField")));

        assertEquals(List.of(), diagnostics.problems());
    }

    private boolean check(String root, Unit... units) {
        return CycleStage.check(ClosureStage.of(root, source(units), new Diagnostics()), diagnostics);
    }

    private List<ErrorCode> codes() {
        return diagnostics.problems().stream().map(Problem::code).toList();
    }
}
