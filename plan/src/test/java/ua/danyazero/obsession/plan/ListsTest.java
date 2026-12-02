package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.plan.Views.*;

public class ListsTest {

    @Test
    void list_takesTheNextNumberOfTheUnit_likeAnyBoundary() {
        var unit = plan(div(reference("app.A"), each(rowWith()), dynamic(), each(rowWith())));

        assertEquals(new BoundaryId(0), component(root(unit), 0).id());
        assertEquals(new BoundaryId(1), list(root(unit), 1).id());
        assertEquals(new BoundaryId(2), assertInstanceOf(BoundaryText.class, root(unit).children().get(2)).id());
        assertEquals(new BoundaryId(3), list(root(unit), 3).id());
    }

    @Test
    void list_keepsItsSourceItemNameItemTypeAndKey() {
        var list = list(root(plan(div(each(rowWith())))), 0);

        assertEquals(state("tasks"), list.source());
        assertEquals("task", list.itemName());
        assertEquals("app.Task", list.itemType());
        assertEquals(new ListKey.Field("id"), list.key());
        assertTrue(list.reactive());
        assertFalse(list.hasEmpty());
        assertNull(list.empty());
    }

    @Test
    void list_ofAConstantSource_isNotReactive() {
        var each = new EachNode(prop("tasks"), item("task"), "app.Task", rowWith(), new ListKey.Field("id"), null, AT);

        assertFalse(list(root(plan(div(each))), 0).reactive());
    }

    @Test
    void list_thatIsNotAQuery_isItsOwnRoot_andHasNoStages() {
        var list = list(root(plan(div(each(rowWith())))), 0);

        assertEquals(state("tasks"), list.root());
        assertEquals(List.of(), list.stages());
    }

    @Test
    void list_ofAQuery_keepsTheRootApartFromTheStages() {
        var sorted = new ListStage.SortedBy("data");
        var source = query(state("tasks"), where(state("filter")), sorted, ListStage.REVERSED);
        var list = list(root(plan(div(eachOf(source, rowWith())))), 0);

        assertEquals(source, list.source());
        assertEquals(state("tasks"), list.root());
        assertEquals(List.of(where(state("filter")), sorted, ListStage.REVERSED), list.stages());
    }

    @Test
    void list_ofAQuery_isReactive_whenOnlyAPredicateReadsState() {
        var filtered = eachOf(query(prop("tasks"), where(state("filter"))), rowWith());
        var sorted = eachOf(query(prop("tasks"), new ListStage.SortedBy("data")), rowWith());

        assertTrue(list(root(plan(div(filtered))), 0).reactive());
        assertFalse(list(root(plan(div(sorted))), 0).reactive());
    }

    @Test
    void row_isAUnitOfItsOwn_withItsOwnNumbersOfElements() {
        var unit = plan(div(
                clickable("button"),
                each(rowWith(clickable("span"), clickable("b")))));

        assertEquals(new Address(0), bound(child(root(unit), 0)).address());

        var row = list(root(unit), 1).row();
        assertEquals(UnitKind.ITEM, row.kind());
        var li = bound(row.roots().getFirst());
        assertEquals(new Address(0), li.address());
        assertEquals(new Address(1), bound(li.children().get(0)).address());
        assertEquals(new Address(2), bound(li.children().get(1)).address());
    }

    @Test
    void row_isAUnitOfItsOwn_withItsOwnNumbersOfBoundaries() {
        var unit = plan(div(reference("app.A"), each(rowWith(reference("app.B"), dynamic()))));

        var li = root(list(root(unit), 1).row());
        assertEquals(new BoundaryId(0), component(li, 0).id());
        assertEquals(new BoundaryId(1), assertInstanceOf(BoundaryText.class, li.children().get(1)).id());
    }

    @Test
    void row_thatReadsItsItem_isBoundWithoutAnEvent() {
        var row = element("li", List.of(attribute("title", item("task"))), List.of(), List.of());

        var li = bound(list(root(plan(div(each(row)))), 0).row().roots().getFirst());

        assertEquals(List.of("title"), li.attributes().stream().map(Attribute::htmlName).toList());
        assertTrue(li.events().isEmpty());
    }

    @Test
    void row_thatIsAComponent_isOneBoundaryWithTheRow_andTakesNoNumber() {
        var row = reference("app.Task",
                content("body", div(text(lit("b")))),
                content("title", text(state("title"))));
        var unit = plan(div(each(row)));

        var component = assertInstanceOf(RowComponent.class, list(root(unit), 0).row().roots().getFirst());

        assertEquals("app.Task", component.qualifiedName());
        assertEquals(new BoundaryId(0), contents(component.arguments()).get(0).id());
        assertEquals(new BoundaryId(1), contents(component.arguments()).get(1).id());
    }

    @Test
    void listInARow_belongsToTheRow() {
        var unit = plan(div(reference("app.A"), each(rowWith(each(rowWith())))));

        var outer = list(root(unit), 1);
        assertEquals(new BoundaryId(1), outer.id());

        var inner = list(root(outer.row()), 0);
        assertEquals(new BoundaryId(0), inner.id());
        assertEquals(UnitKind.ITEM, inner.row().kind());
    }

    @Test
    void emptyView_isAUnitOfItsOwn() {
        var unit = plan(div(clickable("button"), each(rowWith(), div(clickable("p"), reference("app.A")))));

        var list = list(root(unit), 1);
        assertTrue(list.hasEmpty());
        assertEquals(UnitKind.EMPTY, list.empty().kind());

        var empty = root(list.empty());
        assertEquals(new Address(0), bound(empty.children().getFirst()).address());
        assertEquals(new BoundaryId(0), component(empty, 1).id());
    }

    @Test
    void emptyView_doesNotTakeANumberFromTheUnit() {
        var unit = plan(div(each(rowWith(), div(reference("app.A"))), reference("app.B")));

        assertEquals(new BoundaryId(0), list(root(unit), 0).id());
        assertEquals(new BoundaryId(1), component(root(unit), 1).id());
    }

    @Test
    void emptyView_canShowTheContentOfTheOwner() {
        var list = list(root(plan(div(each(rowWith(), new SlotExpression("body", AT))))), 0);

        assertEquals(new SlotPlan("body", 0), list.empty().roots().getFirst());
    }

    @Test
    void row_thatIsNotAnElementOrAComponent_isNamedInTheError() {
        var error = assertThrows(UnsupportedNodeException.class, () -> plan(div(each(text(lit("x"))))));

        assertEquals("app.Home", error.owner());
        assertEquals("a row that is TextNode", error.node());
    }

    @Test
    void unitOfAnotherKind_cannotBeTheRowOrTheEmptyView() {
        var row = new UnitPlan("app.Home", UnitKind.SLOT, List.of());

        assertThrows(IllegalArgumentException.class, () -> new ListPlan(new BoundaryId(0), state("tasks"), "task", "app.Task", new ListKey.Field("id"), Set.of(), row, null));
        assertThrows(IllegalArgumentException.class, () -> new UnitPlan("app.Home", UnitKind.ITEM, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new UnitPlan("app.Home", UnitKind.ITEM,
                List.of(new StaticText(lit("x")))));
    }

    @Test
    void list_knowsWhichFacetsOfTheItemItsRowReads() {
        var row = rowWith(text(read(item("task"), RefFacet.VALUE)), text(read(item("task"), RefFacet.PENDING)));
        var list = list(root(plan(div(each(row)))), 0);

        assertEquals(Set.of("value", "pending"), list.itemReads());
        assertTrue(list.reads(RefFacet.VALUE));
        assertTrue(list.reads(RefFacet.PENDING));
        assertFalse(list.reads(RefFacet.ERROR));
        assertFalse(list.tracksPosition());
    }

    @Test
    void list_tracksThePosition_whenARowReadsItsIndexOrItsEdges() {
        for (var facet : List.of(RefFacet.INDEX, RefFacet.FIRST, RefFacet.LAST)) {
            var list = list(root(plan(div(each(rowWith(text(read(item("task"), facet))))))), 0);

            assertTrue(list.tracksPosition(), facet.name());
        }
    }

    @Test
    void list_countsAReadInsideACondition_andInAnAttribute() {
        var hidden = element("b", List.of(attribute("hidden", read(item("task"), RefFacet.LAST))), List.of(), List.of());
        var row = rowWith(when(div(text(read(item("task"), RefFacet.ERROR))), nothing()), hidden);
        var list = list(root(plan(div(each(row)))), 0);

        assertEquals(Set.of("error", "position"), list.itemReads());
    }

    @Test
    void list_doesNotCountAReadOfAnotherItem_orOfState() {
        var row = rowWith(text(read(item("group"), RefFacet.INDEX)), dynamic());
        var list = list(root(plan(div(each(row)))), 0);

        assertEquals(Set.of(), list.itemReads());
        assertFalse(list.tracksPosition());
    }

    private static ElementNode rowWith(Expression... children) {
        return clickable("li", children);
    }
}
