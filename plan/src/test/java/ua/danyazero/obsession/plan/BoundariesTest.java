package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.plan.Views.*;

public class BoundariesTest {

    @Test
    void childComponents_getTheNextNumbersOfTheUnit() {
        var unit = plan(div(reference("app.A"), div(reference("app.B")), reference("app.C")));

        assertEquals(new BoundaryId(0), component(root(unit), 0).id());
        assertEquals(new BoundaryId(1), component(child(root(unit), 1), 0).id());
        assertEquals(new BoundaryId(2), component(root(unit), 2).id());
    }

    @Test
    void component_getsItsNumberBeforeItsContents_whichFollowInArgumentOrder() {
        var unit = plan(div(
                reference("app.Panel",
                        content("header", div(text(lit("h")))),
                        content("body", div(text(lit("b"))))),
                reference("app.Next")));

        var panel = component(root(unit), 0);
        assertEquals(new BoundaryId(0), panel.id());
        assertEquals("header", contents(panel.arguments()).get(0).slot());
        assertEquals(new BoundaryId(1), contents(panel.arguments()).get(0).id());
        assertEquals(new BoundaryId(2), contents(panel.arguments()).get(1).id());
        assertEquals(new BoundaryId(3), component(root(unit), 1).id());
    }

    @Test
    void contentOfASlot_isAUnitWithItsOwnCounter() {
        var unit = plan(div(reference("app.Panel",
                content("body", div(reference("app.Inner"), dynamic())))));

        var body = contents(component(root(unit), 0).arguments()).getFirst();
        assertEquals(new BoundaryId(1), body.id());

        var inside = root(unitOf(body));
        assertEquals(new BoundaryId(0), component(inside, 0).id());
        assertEquals(new BoundaryId(1), assertInstanceOf(BoundaryText.class, inside.children().get(1)).id());
    }

    @Test
    void dynamicTextBesideOtherChildren_getsABoundary() {
        var unit = plan(div(text(lit("n=")), dynamic(), reference("app.A")));

        var children = root(unit).children();
        assertInstanceOf(StaticText.class, children.get(0));
        assertEquals(new BoundaryId(0), assertInstanceOf(BoundaryText.class, children.get(1)).id());
        assertEquals(new BoundaryId(1), assertInstanceOf(ComponentPlan.class, children.get(2)).id());
    }

    @Test
    void textThatIsTheOnlyChild_hasNoBoundary() {
        var unit = plan(div(element("span", List.of(), List.of(), List.of(), dynamic()), reference("app.A")));

        assertEquals(new BoundaryId(0), component(root(unit), 1).id());
    }

    @Test
    void slotWhoseWholeContentIsAText_usesItsOwnBoundaryForTheText() {
        var unit = plan(div(reference("app.Panel", content("body", dynamic()))));

        var body = assertInstanceOf(TextContent.class, contents(component(root(unit), 0).arguments()).getFirst());
        assertEquals(new BoundaryId(1), body.id());
        assertTrue(body.reactive());
    }

    @Test
    void slotWhoseContentIsAStaticText_isMarkup() {
        var unit = plan(div(reference("app.Panel", content("body", text(lit("hi"))))));

        var body = unitOf(contents(component(root(unit), 0).arguments()).getFirst());

        assertInstanceOf(StaticText.class, body.roots().getFirst());
    }

    @Test
    void addressesAndBoundaryIds_doNotDisturbEachOther() {
        var unit = plan(div(clickable("button"), reference("app.A")));

        assertEquals(new Address(0), bound(child(root(unit), 0)).address());
        assertEquals(new BoundaryId(0), component(root(unit), 1).id());
    }
}
