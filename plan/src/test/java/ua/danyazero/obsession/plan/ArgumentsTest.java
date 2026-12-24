package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import ua.danyazero.obsession.blueprint.Argument;
import ua.danyazero.obsession.blueprint.Target;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static ua.danyazero.obsession.plan.Views.*;

public class ArgumentsTest {

    private static final HandlerExpression PRESS = new HandlerExpression(null, List.of(), lit("x"), AT);

    @Test
    void valueArguments_keepTheirTypesValuesAndTargets_inTheOrderOfTheConstructor() {
        var unit = plan(div(reference("app.Counter",
                argument(new TypeRef.Primitive(PrimitiveKind.INT), lit("1"), new Target.StateSeed("count")),
                argument(TypeRef.declared("java.lang", "String"), prop("title"), new Target.Prop("label")),
                argument(TypeRef.declared("java.lang", "Runnable"), PRESS, new Target.Prop("onPress")),
                argument(new TypeRef.Primitive(PrimitiveKind.INT), lit("2")))));

        assertEquals(List.of(
                new ValueArgument(lit("1"), List.of(new Target.StateSeed("count"))),
                new ValueArgument(prop("title"), List.of(new Target.Prop("label"))),
                new ValueArgument(PRESS, List.of(new Target.Prop("onPress"))),
                new ValueArgument(lit("2"), List.of())
        ), component(root(unit), 0).arguments());
    }

    @Test
    void viewArgument_keepsItsPlace_andHoldsAContentForEachProp() {
        var unit = plan(div(reference("app.Panel",
                argument(TypeRef.declared("java.lang", "String"), lit("t"), new Target.Prop("title")),
                argument(TypeRef.declared("app", "View"), div(text(lit("b"))), new Target.Prop("body"), new Target.Prop("footer")))));

        var arguments = component(root(unit), 0).arguments();

        assertInstanceOf(ValueArgument.class, arguments.get(0));
        var view = assertInstanceOf(ViewArgument.class, arguments.get(1));
        assertEquals(TypeRef.declared("app", "View"), view.type());
        assertEquals(List.of("body", "footer"), view.contents().stream().map(ContentPlan::slot).toList());
        assertEquals(List.of(new BoundaryId(1), new BoundaryId(2)), view.contents().stream().map(ContentPlan::id).toList());
    }

    @Test
    void viewArgumentWithoutAProp_hasNoContent() {
        var unit = plan(div(reference("app.Panel", argument(TypeRef.declared("app", "View"), div()))));

        var view = assertInstanceOf(ViewArgument.class, component(root(unit), 0).arguments().getFirst());
        assertEquals(List.of(), view.contents());
    }

    static List<Arguments> kindArguments = List.of(
            argumentSet("literal", lit("1"), ValueArgument.class),
            argumentSet("variable", state("count"), ValueArgument.class),
            argumentSet("callback", PRESS, ValueArgument.class),
            argumentSet("condition of values", when(lit("a"), lit("b")), ValueArgument.class),
            argumentSet("element", div(), ViewArgument.class),
            argumentSet("text", text(state("count")), ViewArgument.class),
            argumentSet("component", reference("app.Logo"), ViewArgument.class),
            argumentSet("condition of views", when(div(), nothing()), ViewArgument.class)
    );

    @ParameterizedTest
    @FieldSource("kindArguments")
    void argument_isAViewOnlyIfItsValueIsAView(Expression value, Class<? extends ArgumentPlan> kind) {
        var unit = plan(div(reference("app.Card", argument(TypeRef.OBJECT, value, new Target.Prop("value")))));

        assertInstanceOf(kind, component(root(unit), 0).arguments().getFirst());
    }

    @Test
    void componentOfARow_keepsTheItemAsAnArgument() {
        var row = reference("app.Task", argument(TypeRef.declared("app", "Task"), item("task"), new Target.Prop("task")));

        var component = assertInstanceOf(RowComponent.class, list(root(plan(div(each(row)))), 0).row().roots().getFirst());

        assertEquals(List.of(new ValueArgument(item("task"), List.of(new Target.Prop("task")))), component.arguments());
    }

    private static Argument argument(TypeRef type, Expression value, Target... targets) {
        return new Argument(type, type, value, List.of(targets));
    }
}
