package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.SlotExpression;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.plan.Views.*;

public class ShowsTest {

    @Test
    void condition_takesTheNextNumberOfTheUnit_likeAnyBoundary() {
        var unit = plan(div(reference("app.A"), when(div(), nothing()), dynamic(), when(nothing(), div())));

        assertEquals(new BoundaryId(0), component(root(unit), 0).id());
        assertEquals(new BoundaryId(1), show(root(unit), 1).id());
        assertEquals(new BoundaryId(2), assertInstanceOf(BoundaryText.class, root(unit).children().get(2)).id());
        assertEquals(new BoundaryId(3), show(root(unit), 3).id());
    }

    @Test
    void condition_keepsItsValue_andIsReactiveWhenTheValueIs() {
        var show = show(root(plan(div(when(div(), nothing())))), 0);

        assertEquals(state("open"), show.condition());
        assertTrue(show.reactive());
    }

    @Test
    void condition_ofAConstantValue_isNotReactive() {
        var constant = new ConditionExpression(prop("visible"), div(), nothing(), AT);

        assertFalse(show(root(plan(div(constant))), 0).reactive());
    }

    @Test
    void branches_areUnitsOfTheirOwn_withTheirOwnNumbers() {
        var unit = plan(div(
                clickable("button"),
                reference("app.A"),
                when(div(clickable("p"), reference("app.B")), div(clickable("span")))));

        var show = show(root(unit), 2);
        assertEquals(new BoundaryId(1), show.id());
        assertEquals(UnitKind.BRANCH, show.whenTrue().kind());
        assertEquals(UnitKind.BRANCH, show.whenFalse().kind());

        var yes = root(show.whenTrue());
        assertEquals(new Address(0), bound(yes.children().get(0)).address());
        assertEquals(new BoundaryId(0), component(yes, 1).id());
        assertEquals(new Address(0), bound(root(show.whenFalse()).children().getFirst()).address());
    }

    @Test
    void nullBranch_isAUnitWithNoRoot_butStaysAPosition() {
        var show = show(root(plan(div(when(div(), nothing())))), 0);

        assertEquals(1, show.whenTrue().roots().size());
        assertTrue(show.whenFalse().roots().isEmpty());
        assertEquals(UnitKind.BRANCH, show.whenFalse().kind());
    }

    @Test
    void branchThatIsAComponent_hasItsOwnBoundaryInsideTheBranch() {
        var show = show(root(plan(div(reference("app.A"), when(reference("app.Form"), nothing())))), 1);

        var form = assertInstanceOf(ComponentPlan.class, show.whenTrue().roots().getFirst());
        assertEquals("app.Form", form.qualifiedName());
        assertEquals(new BoundaryId(0), form.id());
    }

    @Test
    void elseIf_isAConditionInsideTheElseBranch_withItsOwnBoundaryThere() {
        var chain = when(div(), new ConditionExpression(state("other"), div(), nothing(), AT));
        var outer = show(root(plan(div(reference("app.A"), chain))), 1);

        var inner = assertInstanceOf(ShowPlan.class, outer.whenFalse().roots().getFirst());
        assertEquals(new BoundaryId(0), inner.id());
        assertEquals(state("other"), inner.condition());
    }

    @Test
    void conditionAtTheRootOfAComponent_isTheRootOfItsUnit() {
        var unit = plan(when(div(), nothing()));

        var show = assertInstanceOf(ShowPlan.class, unit.roots().getFirst());
        assertEquals(new BoundaryId(0), show.id());
    }

    @Test
    void branchThatShowsTheContentOfTheOwner_isASlot() {
        var show = show(root(plan(div(new SlotExpression("header", AT), when(new SlotExpression("body", AT), nothing())))), 1);

        assertEquals(new SlotPlan("body", 0), show.whenTrue().roots().getFirst());
    }

    @Test
    void conditionInsideAListRow_belongsToTheRow() {
        var row = clickable("li", when(div(), nothing()));
        var list = list(root(plan(div(each(row)))), 0);

        assertEquals(new BoundaryId(0), show(root(list.row()), 0).id());
    }

    @Test
    void conditionPassedAsTheContentOfAComponent_isAUnitWithTheConditionAsItsRoot() {
        var unit = plan(div(reference("app.Panel", content("body", when(div(), nothing())))));

        var body = contents(component(root(unit), 0).arguments()).getFirst();
        var inside = unitOf(body);

        assertEquals(UnitKind.SLOT, inside.kind());
        assertInstanceOf(ShowPlan.class, inside.roots().getFirst());
    }

    @Test
    void conditionThatIsAValue_isNotTheContentOfAComponent() {
        var value = new ConditionExpression(state("open"), lit("a"), lit("b"), AT);
        var unit = plan(div(reference("app.Panel", content("title", value))));

        assertTrue(contents(component(root(unit), 0).arguments()).isEmpty());
    }

    @Test
    void branchThatIsAList_hasTheListAsItsRoot() {
        var show = assertInstanceOf(ShowPlan.class, root(plan(div(when(div(), each(div()))))).children().getFirst());

        assertEquals(UnitKind.BRANCH, show.whenFalse().kind());
        assertInstanceOf(ListPlan.class, show.whenFalse().roots().getFirst());
    }

    @Test
    void branchThatIsText_isNamedInTheError() {
        var error = assertThrows(UnsupportedNodeException.class, () -> plan(div(when(text(lit("x")), div()))));

        assertEquals("app.Home", error.owner());
        assertEquals("a branch that is TextNode", error.node());
    }

    @Test
    void conditionThatIsAWholeRow_isNamedInTheError() {
        var error = assertThrows(UnsupportedNodeException.class, () -> plan(div(each(when(div(), div())))));

        assertEquals("a row that is ConditionExpression", error.node());
    }

    @Test
    void unitOfAnotherKind_cannotBeABranch() {
        var other = new UnitPlan("app.Home", UnitKind.SLOT, List.of());
        var branch = new UnitPlan("app.Home", UnitKind.BRANCH, List.of());

        assertThrows(IllegalArgumentException.class, () -> new ShowPlan(new BoundaryId(0), state("open"), other, branch));
        assertThrows(IllegalArgumentException.class, () -> new UnitPlan("app.Home", UnitKind.BRANCH,
                List.of(new StaticText(lit("x")))));
        assertThrows(IllegalArgumentException.class, () -> new UnitPlan("app.Home", UnitKind.BRANCH,
                List.of(new SlotPlan("a", 0), new SlotPlan("b", 1))));
    }
}
