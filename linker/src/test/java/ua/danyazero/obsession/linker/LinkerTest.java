package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.plan.ElementPlan;
import ua.danyazero.obsession.plan.StaticText;
import ua.danyazero.obsession.plan.UnitKind;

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
        assertEquals("wgutgk", result.idOf("app.Counter"));
        assertEquals(List.of("app.Home", "app.Counter"), List.copyOf(result.views().keySet()));
        assertNotNull(result.viewOf("app.Home"));
    }

    @Test
    void everyViewOfTheResult_hasAPlan_ofTheSameOwner() {
        var result = Linker.link("app.Home", source(
                component("app.Home", ref("app.Badge", 5, arg("label", lit("hi"))), ref("app.Counter", 6)),
                component("app.Badge", text(prop("label"))),
                stateful("app.Counter")));

        assertEquals(List.copyOf(result.views().keySet()), List.copyOf(result.plans().keySet()));
        assertEquals("app.Home", result.planOf("app.Home").owner());
        assertEquals("app.Counter", result.planOf("app.Counter").owner());
        assertNull(result.planOf("app.Badge"));
    }

    @Test
    void unitThatIsInlined_isPartOfThePlanOfItsParent() {
        var result = Linker.link("app.Home", source(
                component("app.Home", ref("app.Badge", 5, arg("label", lit("hi")))),
                component("app.Badge", text(prop("label")))));

        var home = result.planOf("app.Home");
        assertEquals(UnitKind.COMPONENT, home.kind());
        var page = assertInstanceOf(ElementPlan.class, home.roots().getFirst());
        var badge = assertInstanceOf(ElementPlan.class, page.children().getFirst());
        assertEquals(new StaticText(lit("hi")), badge.children().getFirst());
    }

    @Test
    void componentWithALoader_isNotInlined_andGetsAViewOfItsOwn() {
        var result = Linker.link("app.Home", source(
                component("app.Home", ref("app.Tasks", 5)),
                loading("app.Tasks", text(lit("t")))));

        assertEquals(List.of(), result.problems());
        assertEquals(List.of("app.Home", "app.Tasks"), List.copyOf(result.views().keySet()));
        assertNotNull(result.planOf("app.Tasks"));
    }

    @Test
    void componentWithAQuery_isNotInlined_andGetsAViewOfItsOwn() {
        var result = Linker.link("app.Home", source(
                component("app.Home", ref("app.Search", 5)),
                querying("app.Search", text(lit("t")))));

        assertEquals(List.of(), result.problems());
        assertEquals(List.of("app.Home", "app.Search"), List.copyOf(result.views().keySet()));
        assertNotNull(result.planOf("app.Search"));
    }

    @Test
    void componentWithAQuery_canBeInABranch_alsoThroughAnotherComponent() {
        var condition = new ConditionExpression(new VariableExpression("open", VariableKind.STATE, at(4)),
                ref("app.Panel", 5), ref("app.Search", 6), at(4));
        var result = Linker.link("app.Home", source(
                stateful("app.Home", condition),
                component("app.Panel", ref("app.Stats", 3)),
                querying("app.Stats"),
                querying("app.Search")));

        assertEquals(List.of(), result.problems());
        assertNotNull(result.planOf("app.Stats"));
        assertNotNull(result.planOf("app.Search"));
    }

    @Test
    void componentWithALoader_thatTheBrowserCreates_isReported_alsoThroughAnotherComponent() {
        var condition = new ConditionExpression(new VariableExpression("open", VariableKind.STATE, at(4)),
                ref("app.Panel", 5), ref("app.Tasks", 6), at(4));
        var result = Linker.link("app.Home", source(
                stateful("app.Home", condition),
                stateful("app.Panel", ref("app.Badge", 2)),
                component("app.Badge", ref("app.Stats", 3)),
                loading("app.Stats"),
                loading("app.Tasks")));

        assertEquals(List.of(ErrorCode.LINK_LOADER_IN_CREATED_UNIT, ErrorCode.LINK_LOADER_IN_CREATED_UNIT),
                result.problems().stream().map(Problem::code).toList());
        assertEquals(List.of(List.of("app.Stats"), List.of("app.Tasks")),
                result.problems().stream().map(Problem::args).toList());
    }

    @Test
    void withErrors_thereAreNoPlans() {
        var result = Linker.link("app.Home", source(
                component("app.Home", ref("app.Gone", 1), ref("app.Badge", 2)),
                component("app.Badge", text(prop("label")))));

        assertTrue(result.hasErrors());
        assertTrue(result.plans().isEmpty());
    }

    @Test
    void viewWithANodeThePlanDoesNotKnow_isAnErrorOfTheBuild_notACrash() {
        var condition = new ConditionExpression(lit("c"), text(lit("a")), div(), at(1));
        var result = Linker.link("app.Home", source(
                component("app.Home", condition),
                stateful("app.Counter")));

        assertEquals(List.of(ErrorCode.LINK_PLAN_UNSUPPORTED),
                result.problems().stream().map(Problem::code).toList());
        assertEquals(List.of("app.Home", "a branch that is TextNode"), result.problems().getFirst().args());
        assertTrue(result.plans().isEmpty());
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
    void cycle_isReportedByTheLinker_andNothingIsInlined() {
        var result = Linker.link("app.A", source(
                stateful("app.A", ref("app.B", 1)),
                component("app.B", ref("app.A", 1))));

        assertEquals(List.of(ErrorCode.LINK_COMPONENT_CYCLE),
                result.problems().stream().map(Problem::code).toList());
        assertTrue(result.views().isEmpty());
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

    @Test
    void result_hasEveryUnitOfTheClosure_alsoTheInlinedOnes() {
        var badge = component("app.Badge", text(prop("label")));
        var result = Linker.link("app.Home", source(
                component("app.Home", ref("app.Badge", 5, arg("label", lit("hi"))), ref("app.Counter", 6)),
                badge,
                stateful("app.Counter"),
                stateful("app.Unused")));

        assertEquals(List.of("app.Home", "app.Badge", "app.Counter"), List.copyOf(result.units().keySet()));
        assertSame(badge, result.unitOf("app.Badge"));
        assertNull(result.unitOf("app.Unused"));
    }

    @Test
    void withErrors_theUnitsThatWereFound_stayInTheResult() {
        var result = Linker.link("app.Home", source(
                component("app.Home", ref("app.Gone", 1), ref("app.Badge", 2)),
                component("app.Badge", text(prop("label")))));

        assertTrue(result.hasErrors());
        assertEquals(List.of("app.Home", "app.Badge"), List.copyOf(result.units().keySet()));
    }
}
