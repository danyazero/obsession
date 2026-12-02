package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.plan.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.linker.Blueprints.*;

public class ListsTest {

    private static final VariableExpression ITEM = new VariableExpression("task", VariableKind.LOOP_ITEM, at(5));

    @Test
    void rowThatIsAReactiveComponent_staysAReference_andBecomesTheComponentOfTheRow() {
        var result = Linker.link("app.Home", source(
                component("app.Home", each(ref("app.Task", 5, arg("task", ITEM)), null)),
                stateful("app.Task")));

        assertEquals(List.of(), result.problems());
        assertTrue(result.views().containsKey("app.Task"));

        var element = assertInstanceOf(ElementPlan.class, result.planOf("app.Home").roots().getFirst());
        assertFalse(element.children().isEmpty());
        var list = assertInstanceOf(ListPlan.class, element.children().getFirst());
        var row = assertInstanceOf(RowComponent.class, list.row().roots().getFirst());
        assertEquals("app.Task", row.qualifiedName());
    }

    @Test
    void rowThatIsAStaticComponent_isPlacedInTheRow_withTheItemInPlaceOfTheProp() {
        var result = Linker.link("app.Home", source(
                component("app.Home", each(ref("app.Task", 5, arg("task", ITEM)), null)),
                withView("app.Task", li(prop("task")))));

        assertEquals(List.of(), result.problems());
        assertFalse(result.views().containsKey("app.Task"));

        var node = assertInstanceOf(ElementNode.class, result.views().get("app.Home"));
        assertFalse(node.children().isEmpty());
        var each = assertInstanceOf(EachNode.class, node.children().getFirst());
        var row = assertInstanceOf(ElementNode.class, each.body());
        var attribute = assertInstanceOf(Attribute.class, row.attributes().getFirst());
        assertEquals(ITEM, attribute.value());

        var element = assertInstanceOf(ElementPlan.class, result.planOf("app.Home").roots().getFirst());
        assertFalse(element.children().isEmpty());
        var list = assertInstanceOf(ListPlan.class, element.children().getFirst());
        assertInstanceOf(BoundElement.class, list.row().roots().getFirst());
    }

    @Test
    void componentInTheEmptyView_isPartOfTheClosure() {
        var result = Linker.link("app.Home", source(
                component("app.Home", each(li(lit("x")), ref("app.Nothing", 7))),
                stateful("app.Nothing")));

        assertEquals(List.of(), result.problems());
        assertTrue(result.views().containsKey("app.Nothing"));

        var element = assertInstanceOf(ElementPlan.class, result.planOf("app.Home").roots().getFirst());
        assertFalse(element.children().isEmpty());
        var list = assertInstanceOf(ListPlan.class, element.children().getFirst());
        assertEquals(UnitKind.EMPTY, list.empty().kind());
        assertInstanceOf(ComponentPlan.class, list.empty().roots().getFirst());
    }

    @Test
    void rowThatBecomesText_afterPlacing_isAnErrorOfTheBuild() {
        var result = Linker.link("app.Home", source(
                component("app.Home", each(ref("app.Label", 5), null)),
                withView("app.Label", text(lit("x")))));

        assertEquals(1, result.problems().size());
        assertEquals("a row that is TextNode", result.problems().getFirst().args().get(1));
        assertTrue(result.plans().isEmpty());
    }

    private static EachNode each(Expression row, Expression empty) {
        return new EachNode(new VariableExpression("tasks", VariableKind.STATE, at(4)), ITEM, "app.Task", row, new ListKey.Field("id"), empty, at(4));
    }

    private static ElementNode li(Expression title) {
        var attribute = new Attribute("title", "title", title, AttributeKind.VALUE, at(6));

        return new ElementNode("li", TagKind.NORMAL, List.of(attribute), List.of(), List.of(), List.of(), at(6));
    }
}
