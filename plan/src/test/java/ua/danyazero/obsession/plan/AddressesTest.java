package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.EnumConstantExpression;
import ua.danyazero.obsession.blueprint.expression.TagKind;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static ua.danyazero.obsession.plan.Views.*;

public class AddressesTest {

    @Test
    void elementWithoutBindings_isPlain() {
        var unit = plan(div(element("p", List.of(attribute("title", lit("a"))), List.of(), List.of(), text(lit("hi")))));

        assertInstanceOf(PlainElement.class, root(unit));
        assertInstanceOf(PlainElement.class, child(root(unit), 0));
    }

    @Test
    void eventDynamicAttributeAndTextThatReadsState_makeAnElementBound() {
        var unit = plan(div(
                clickable("button"),
                element("p", List.of(attribute("title", state("title"))), List.of(), List.of()),
                element("span", List.of(), List.of(), List.of(), dynamic())));

        assertInstanceOf(PlainElement.class, root(unit));
        assertEquals(0, bound(child(root(unit), 0)).address().value());
        assertEquals(1, bound(child(root(unit), 1)).address().value());
        assertEquals(2, bound(child(root(unit), 2)).address().value());
    }

    @Test
    void numbersGoDepthFirst_parentBeforeChildren() {
        var unit = plan(clickable("div",
                clickable("section", clickable("a")),
                clickable("b")));

        assertEquals(new Address(0), bound(root(unit)).address());
        assertEquals(new Address(1), bound(child(root(unit), 0)).address());
        assertEquals(new Address(2), bound(child(child(root(unit), 0), 0)).address());
        assertEquals(new Address(3), bound(child(root(unit), 1)).address());
    }

    @Test
    void numberingSkipsPlainElements() {
        var unit = plan(div(clickable("a"), div(div(clickable("b")))));

        assertEquals(new Address(0), bound(child(root(unit), 0)).address());
        var inner = child(child(root(unit), 1), 0);
        assertEquals(new Address(1), bound(child(inner, 0)).address());
    }

    @Test
    void dynamicTextBesideOtherChildren_doesNotBindItsParent() {
        var unit = plan(div(text(lit("n=")), dynamic()));

        assertInstanceOf(PlainElement.class, root(unit));
    }

    @Test
    void constantAttributes_doNotBind() {
        var constant = new EnumConstantExpression("ua.Type", "BUTTON", AT);

        var unit = plan(element("button", List.of(attribute("type", constant)), List.of(), List.of()));

        assertInstanceOf(PlainElement.class, root(unit));
    }

    @Test
    void mountOfAWidget_makesAnElementBound_alsoWhenItsArgumentsAreConstants() {
        var mount = mount(lit("line"));

        var chart = bound(root(plan(mounted(mount, text(lit("Loading"))))));

        assertEquals(new Address(0), chart.address());
        assertEquals(mount, chart.mount());
        assertEquals(List.of(new StaticText(lit("Loading"))), chart.children());
    }

    @Test
    void mountOfAWidget_staysOnAnElementThatIsBoundForAnotherReason() {
        var mount = mount(state("points"));
        var element = new ElementNode("div", TagKind.NORMAL, List.of(), List.of(click()), List.of(), mount, List.of(), AT);

        assertEquals(mount, bound(root(plan(element))).mount());
    }

    @Test
    void contentOfASlot_isNumberedFromZeroInItsOwnUnit() {
        var home = clickable("div", reference("app.Panel", content("body", clickable("button"))));

        var unit = plan(home);

        assertEquals(new Address(0), bound(root(unit)).address());
        var body = unitOf(contents(component(root(unit), 0).arguments()).getFirst());
        assertEquals(new Address(0), bound(root(body)).address());
    }

    @Test
    void textThatIsTheOnlyChild_isTheValueOfTheBoundElement() {
        var value = state("count");

        var unit = plan(element("span", List.of(), List.of(), List.of(), text(value)));

        assertEquals(value, bound(root(unit)).text());
        assertEquals(List.of(), bound(root(unit)).children());
    }

}
