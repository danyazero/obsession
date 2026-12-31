package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ua.danyazero.obsession.linker.Blueprints.at;

public class ChildrenTest {

    private static final Expression ONE = new LiteralExpression(1, LiteralKind.INT, at(1));
    private static final Expression TWO = new LiteralExpression(2, LiteralKind.INT, at(1));

    @Test
    void element_listsAttributesEventsStylesTheMountThenChildren() {
        var attribute = new Attribute("class", "className", ONE, AttributeKind.CLASS, at(1));
        var event = new EventAttribute("onclick", "onclick", true, ONE, at(1));
        var style = new StyleVariable("--gap", ONE);
        var mount = new WidgetMount(new JsExport("acme/charts.js", "line"), List.of(TWO), null, at(1));
        var element = new ElementNode("div", TagKind.NORMAL, List.of(attribute), List.of(event), List.of(style), mount,
                List.of(TWO), at(1));

        assertEquals(List.of(attribute, event, style, mount, TWO), Children.of(element));
    }

    @Test
    void mount_listsItsArguments_andACallOfAWidgetItsReceiverThenItsArguments() {
        var read = new WidgetRead("chart", at(1));

        assertEquals(List.of(ONE, TWO), Children.of(new WidgetMount(new JsExport("acme/charts.js", "line"), List.of(ONE, TWO), "chart", at(1))));
        assertEquals(List.of(read, ONE), Children.of(new WidgetCall(read, "zoom", List.of(ONE), at(1))));
        assertTrue(Children.of(read).isEmpty());
    }

    @Test
    void reference_listsItsArguments_inTheOrderOfTheConstructor() {
        var reference = new ComponentReference("app.Row", List.of(
                new Argument(new TypeRef.Primitive(PrimitiveKind.INT), new TypeRef.Primitive(PrimitiveKind.INT), TWO, List.of(new Target.StateSeed("seed"))),
                new Argument(TypeRef.declared("java.lang", "String"), TypeRef.declared("java.lang", "String"), ONE, List.of())), at(1));

        assertEquals(List.of(TWO, ONE), Children.of(reference));
    }

    @Test
    void handler_listsParametersThenBody() {
        var parameter = new VariableExpression("e", VariableKind.EVENT, at(1));
        var handler = new HandlerExpression(null, List.of(parameter), ONE, at(1));

        assertEquals(List.of(parameter, ONE), Children.of(handler));
    }

    @Test
    void leaves_haveNoChildren() {
        assertTrue(Children.of(ONE).isEmpty());
        assertTrue(Children.of(new VariableExpression("x", VariableKind.LOCAL, at(1))).isEmpty());
        assertTrue(Children.of(new EnumConstantExpression("app.Theme", "DARK", at(1))).isEmpty());
        assertTrue(Children.of(Expression.ERROR).isEmpty());
    }

    @Test
    void each_listsSourceItemAndBody() {
        var item = new VariableExpression("task", VariableKind.LOOP_ITEM, at(1));
        var each = new EachNode(ONE, item, TypeRef.declared("app", "Task"), TWO, new ListKey.Field("id"), at(1));

        assertEquals(List.of(ONE, item, TWO), Children.of(each));
    }

    @Test
    void refRead_listsItsRef() {
        var item = new VariableExpression("task", VariableKind.LOOP_ITEM, at(1));

        assertEquals(List.of(item), Children.of(new RefRead(item, RefFacet.VALUE, at(1))));
    }

    @Test
    void standardCall_listsItsArgumentsInOrder() {
        assertEquals(List.of(ONE, TWO), Children.of(new StandardCall(StandardFunction.STRING_EQUALS, List.of(ONE, TWO), at(1))));
    }

    @Test
    void itemPlace_listsItsRef() {
        var item = new VariableExpression("task", VariableKind.LOOP_ITEM, at(1));

        assertEquals(List.of(item), Children.of(new ItemPlace(item, List.of("title"), at(1))));
    }

    @Test
    void refAction_listsItsRefItsChangesThenItsValue_andSkipsAMissingValue() {
        assertEquals(List.of(ONE, TWO), Children.of(RefAction.patch(ONE, List.of(new FieldValue("data", TWO)), at(1))));
        assertEquals(List.of(ONE, TWO), Children.of(RefAction.replace(ONE, TWO, at(1))));
        assertEquals(List.of(ONE), Children.of(RefAction.remove(ONE, at(1))));
    }

    @Test
    void recordPatch_listsItsBaseThenItsChanges() {
        assertEquals(List.of(ONE, TWO), Children.of(new RecordPatch(ONE, List.of(new FieldValue("data", TWO)), at(1))));
    }

    @Test
    void listQuery_listsItsRootThenTheItemAndThePredicateOfEachWhere() {
        var item = new VariableExpression("t", VariableKind.LOCAL, at(1));
        var query = new ListQuery(ONE, List.of(new ListStage.SortedBy("data"), new ListStage.Where(item, TWO)), at(1));

        assertEquals(List.of(ONE, item, TWO), Children.of(query));
    }
}
