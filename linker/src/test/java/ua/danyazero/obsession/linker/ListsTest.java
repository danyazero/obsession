package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.plan.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.linker.Blueprints.*;

public class ListsTest {

    private static final VariableExpression ITEM = new VariableExpression("task", VariableKind.LOOP_ITEM, at(5));

    @Test
    void rowThatIsAReactiveComponent_staysAReference_andBecomesTheComponentOfTheRow() {
        var result = Linker.link("app.Home", source(
                component("app.Home", each(ref("app.Task", 5, arg("task", ITEM)))),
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
                component("app.Home", each(ref("app.Task", 5, arg("task", ITEM)))),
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
    void rowThatBecomesText_afterPlacing_isAnErrorOfTheBuild() {
        var result = Linker.link("app.Home", source(
                component("app.Home", each(ref("app.Label", 5))),
                withView("app.Label", text(lit("x")))));

        assertEquals(1, result.problems().size());
        assertEquals("a row that is TextNode", result.problems().getFirst().args().get(1));
        assertTrue(result.plans().isEmpty());
    }

    @Test
    void rowThatIsAComponentWithALoader_isReported() {
        var result = Linker.link("app.Home", source(
                component("app.Home", each(ref("app.Task", 5, arg("task", ITEM)))),
                loading("app.Task")));

        assertEquals(List.of(ErrorCode.LINK_LOADER_IN_CREATED_UNIT),
                result.problems().stream().map(Problem::code).toList());
        assertEquals(List.of("app.Task"), result.problems().getFirst().args());
    }

    @Test
    void rowThatIsAComponentWithAQuery_isPermitted_andKeepsItsOwnView() {
        var result = Linker.link("app.Home", source(
                component("app.Home", each(ref("app.Task", 5, arg("task", ITEM)))),
                querying("app.Task")));

        assertEquals(List.of(), result.problems());
        assertNotNull(result.planOf("app.Task"));
    }

    private static EachNode each(Expression row) {
        return new EachNode(new VariableExpression("tasks", VariableKind.STATE, at(4)), ITEM, TypeRef.declared("app", "Task"), row, new ListKey.Field("id"), at(4));
    }

    private static ElementNode li(Expression title) {
        var attribute = new Attribute("title", "title", title, AttributeKind.VALUE, at(6));

        return new ElementNode("li", TagKind.NORMAL, List.of(attribute), List.of(), List.of(), null, List.of(), at(6));
    }
}
