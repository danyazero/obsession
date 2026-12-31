package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.plan.*;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class JsTemplateTest {

    private static final Position AT = Position.NONE;

    @Test
    void template_keepsTheConstantParts_andDropsEveryDynamicValue() {
        var unit = unit(new BoundElement("li", TagKind.NORMAL, new Address(0),
                List.of(attribute("class", string("big"), AttributeKind.CLASS), attribute("title", variable("hint"), AttributeKind.VALUE)),
                List.of(),
                List.of(new StyleVariable("--size", variable("size"))), null,
                List.of(),
                variable("title")));

        assertEquals("<li class=\"big\" o:id=\"0\" style=\"\"></li>", JsTemplate.html(unit, Map.of()));
    }

    @Test
    void dynamicText_andChildComponent_areEmptyPairs_andOnlyTheComponentHasAHash() {
        var unit = unit(new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of(
                new BoundaryText(new BoundaryId(0), variable("count")),
                new ComponentPlan("app.Badge", new BoundaryId(1), List.of()))));

        assertEquals("<p><!--$ id=0--><!--/--><!--$h77c1 id=1--><!--/--></p>", JsTemplate.html(unit, Map.of("app.Badge", "h77c1")));
    }

    @Test
    void condition_isAnEmptyPair() {
        var p = new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of());
        var unit = unit(new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                new ShowPlan(new BoundaryId(0), variable("open"),
                        new UnitPlan("app.Row", UnitKind.BRANCH, List.of(p)),
                        new UnitPlan("app.Row", UnitKind.BRANCH, List.of())))));

        assertEquals("<div><!--$ id=0--><!--/--></div>", JsTemplate.html(unit, Map.of()));
    }

    @Test
    void list_isAnEmptyPair() {
        var li = new PlainElement("li", TagKind.NORMAL, List.of(), List.of(), List.of());
        var unit = unit(new PlainElement("ul", TagKind.NORMAL, List.of(), List.of(), List.of(
                new ListPlan(new BoundaryId(0), variable("tasks"), "task", TypeRef.declared("app", "Task"), new ListKey.Field("id"), java.util.Set.of(),
                        new UnitPlan("app.Row", UnitKind.ITEM, List.of(li))))));

        assertEquals("<ul><!--$ id=0--><!--/--></ul>", JsTemplate.html(unit, Map.of()));
    }

    @Test
    void slot_isAnEmptyPairWithItsNumber() {
        var unit = unit(new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(
                new SlotPlan("header", 0),
                new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of(new SlotPlan("body", 1))))));

        assertEquals("<div><!--& s=0--><!--/--><p><!--& s=1--><!--/--></p></div>", JsTemplate.html(unit, Map.of()));
    }

    @Test
    void childComponentOutsideTheClosure_isRejected() {
        var unit = unit(new ComponentPlan("app.Badge", new BoundaryId(0), List.of()));

        assertThrows(IllegalArgumentException.class, () -> JsTemplate.html(unit, Map.of()));
    }

    @Test
    void oneRootElement_isAnElement_andEveryOtherShapeIsNodes() {
        var p = new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of());

        assertEquals(TemplateShape.ELEMENT, JsTemplate.shape(unit(p)));
        assertEquals(TemplateShape.NODES, JsTemplate.shape(new UnitPlan("app.Row", UnitKind.SLOT, List.of(p, p))));
        assertEquals(TemplateShape.NODES, JsTemplate.shape(unit(new ComponentPlan("app.Badge", new BoundaryId(0), List.of()))));
        assertEquals(TemplateShape.NODES, JsTemplate.shape(unit(new BoundaryText(new BoundaryId(0), variable("count")))));
    }

    @Test
    void oneRootElement_isPrintedWithTemplate_andOtherShapesWithFragment() {
        var p = new PlainElement("p", TagKind.NORMAL, List.of(), List.of(), List.of());
        var imports = new Imports(RuntimeFixture.MANIFEST, List.of());

        assertEquals("template(\"<p></p>\")", JsTemplate.print(unit(p), Map.of(), imports));
        assertEquals("fragment(\"<p></p><p></p>\")", JsTemplate.print(new UnitPlan("app.Row", UnitKind.SLOT, List.of(p, p)), Map.of(), imports));

        var header = new JsWriter();
        imports.print(header);
        assertEquals("""
                import {
                  fragment,
                  template
                } from "./runtime.4f2a9c1e.js";
                """, header.finish());
    }

        private static UnitPlan unit(PlanNode... roots) {
        return new UnitPlan("app.Row", UnitKind.COMPONENT, List.of(roots));
    }

    private static Attribute attribute(String name, Expression value, AttributeKind kind) {
        return new Attribute(name, name, value, kind, AT);
    }

    private static Expression string(String value) {
        return new LiteralExpression(value, LiteralKind.STRING, AT);
    }

    private static Expression variable(String name) {
        return new VariableExpression(name, VariableKind.STATE, AT);
    }
}
