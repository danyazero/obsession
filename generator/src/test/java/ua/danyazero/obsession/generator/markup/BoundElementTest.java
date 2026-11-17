package ua.danyazero.obsession.generator.markup;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.plan.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class BoundElementTest {

    private static final VariableExpression COUNT = new VariableExpression("count", VariableKind.STATE, Position.NONE);
    private static final VariableExpression TITLE = new VariableExpression("title", VariableKind.PROP, Position.NONE);

    @Test
    void address_isConstant_andComesAfterTheConstantAttributes() {
        var element = bound("button", 3, List.of(constant("type", "button")), List.of(), List.of(click()), text("+"));

        assertEquals(List.of(new Static("<button type=\"button\" o:id=\"3\">+</button>")), build(element));
    }

    @Test
    void textContent_isTheOnlyChild_withoutABoundary() {
        var element = bound("span", 0, List.of(), List.of(), List.of(new TextContentBinding(COUNT)));

        assertEquals(List.of(new Static("<span o:id=\"0\">"), new Text(COUNT), new Static("</span>")), build(element));
    }

    @Test
    void dynamicAttributes_comeAfterTheAddress_inTheOrderOfTheBindings() {
        var element = bound("a", 1, List.of(constant("class", "link")), List.of(), List.of(
                new AttributeBinding(dynamic("href", TITLE, AttributeKind.VALUE)),
                click(),
                new AttributeBinding(dynamic("disabled", COUNT, AttributeKind.BOOLEAN))));

        assertEquals(List.of(
                new Static("<a class=\"link\" o:id=\"1\""),
                new Attribute("href", TITLE, AttributeKind.VALUE),
                new Attribute("disabled", COUNT, AttributeKind.BOOLEAN),
                new Static("></a>")), build(element));
    }

    @Test
    void styleAttribute_isLast_withTheConstantDeclarationsFirst() {
        var element = bound("div", 0, List.of(), List.of(new StyleVariable("--w", string("1px"))), List.of(
                new StyleBinding(new StyleVariable("--h", COUNT)),
                new AttributeBinding(dynamic("title", TITLE, AttributeKind.VALUE))));

        assertEquals(List.of(
                new Static("<div o:id=\"0\""),
                new Attribute("title", TITLE, AttributeKind.VALUE),
                new Static(" style=\"--w:1px;"),
                new Style("--h", COUNT),
                new Static("\"></div>")), build(element));
    }

    @Test
    void onlyDynamicStyles_stillWriteTheStyleAttribute() {
        var element = bound("div", 0, List.of(), List.of(), List.of(new StyleBinding(new StyleVariable("--h", COUNT))));

        assertEquals(List.of(new Static("<div o:id=\"0\" style=\""), new Style("--h", COUNT), new Static("\"></div>")), build(element));
    }

    @Test
    void events_haveNoOperation() {
        assertEquals(List.of(new Static("<button o:id=\"0\"></button>")), build(bound("button", 0, List.of(), List.of(), List.of(click()))));
    }

    @Test
    void boundElement_isAChildLikeAPlainElement_andTheConstantsAroundItMerge() {
        var unit = new UnitPlan("app.Home", UnitKind.COMPONENT, List.of(new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of(
                text("n="), bound("b", 0, List.of(), List.of(), List.of(new TextContentBinding(COUNT))), text("!")))));

        assertEquals(List.of(new Static("<p>n=<b o:id=\"0\">"), new Text(COUNT), new Static("</b>!</p>")), MarkupBuilder.build(unit).ops());
    }

    @Test
    void voidElement_withABoundText_isRejected() {
        var element = new BoundElement("input", TagKind.VOID, new Address(0), List.of(), List.of(), List.of(new TextContentBinding(COUNT)), List.of());

        assertThrows(IllegalArgumentException.class, () -> build(element));
    }

    @Test
    void voidElement_withABoundAttribute_hasNoClosingTag() {
        var element = new BoundElement("input", TagKind.VOID, new Address(2), List.of(), List.of(),
                List.of(new AttributeBinding(dynamic("value", TITLE, AttributeKind.VALUE))), List.of());

        assertEquals(List.of(new Static("<input o:id=\"2\""), new Attribute("value", TITLE, AttributeKind.VALUE), new Static(">")), build(element));
    }

    private static List<Op> build(PlanNode root) {
        return MarkupBuilder.build(new UnitPlan("app.Home", UnitKind.COMPONENT, List.of(root))).ops();
    }

    private static BoundElement bound(String tag, int address, List<ua.danyazero.obsession.blueprint.expression.Attribute> attributes,
                                      List<StyleVariable> styles, List<Binding> bindings, PlanNode... children) {
        return new BoundElement(tag, TagKind.NORMAL, new Address(address), attributes, styles, bindings, List.of(children));
    }

    private static ua.danyazero.obsession.blueprint.expression.Attribute constant(String name, String value) {
        return dynamic(name, string(value), AttributeKind.VALUE);
    }

    private static ua.danyazero.obsession.blueprint.expression.Attribute dynamic(String name, Expression value, AttributeKind kind) {
        return new ua.danyazero.obsession.blueprint.expression.Attribute(name, name, value, kind, Position.NONE);
    }

    private static EventBinding click() {
        return new EventBinding(new EventAttribute("onclick", "click", true, string("handler"), Position.NONE));
    }

    private static StaticText text(String value) {
        return new StaticText(string(value));
    }

    private static LiteralExpression string(String value) {
        return new LiteralExpression(value, LiteralKind.STRING, Position.NONE);
    }
}
