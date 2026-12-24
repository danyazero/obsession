package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.LocalBinding;
import ua.danyazero.obsession.blueprint.RefFacet;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.plan.Views.*;

public class LocalsTest {

    private static final TypeRef TASKS = TypeRef.reactiveList(TypeRef.declared("app", "Task"));

    @Test
    void localsOfRender_areInTheUnitOfTheComponent_inTheOrderOfTheDeclarations() {
        var count = new ListSize(derived("open"), AT);
        var unit = plan(new LetExpression(
                List.of(new LocalBinding("open", TASKS, TASKS, state("tasks"), AT), new LocalBinding("count", new TypeRef.Primitive(PrimitiveKind.INT), new TypeRef.Primitive(PrimitiveKind.INT), count, AT)),
                div(text(derived("count"))), AT));

        assertEquals(List.of(new LocalPlan("open", TASKS, state("tasks")), new LocalPlan("count", new TypeRef.Primitive(PrimitiveKind.INT), count)), unit.locals());
        assertEquals("div", root(unit).tag());
    }

    @Test
    void letInsideAnElement_putsItsLocalsInTheUnitThatContainsIt_andTheFirstLetComesFirst() {
        var unit = plan(div(
                let(List.of(binding("a", state("x"))), div(text(derived("a")))),
                let(List.of(binding("b", state("y"))), div(text(derived("b"))))));

        assertEquals(List.of("a", "b"), names(unit));
        assertEquals(2, root(unit).children().size());
    }

    @Test
    void letInABranch_isInThePlanOfTheBranch_andNotInTheComponent() {
        var unit = plan(div(when(let(List.of(binding("open", state("tasks"))), div(text(derived("open")))), nothing())));
        var show = show(root(unit), 0);

        assertEquals(List.of(), unit.locals());
        assertEquals(List.of("open"), names(show.whenTrue()));
        assertEquals("div", root(show.whenTrue()).tag());
    }

    @Test
    void letInARow_isInThePlanOfTheRow() {
        var row = let(List.of(binding("done", read(item("task"), RefFacet.VALUE))), div(text(derived("done"))));
        var unit = plan(div(each(row)));
        var list = list(root(unit), 0);

        assertEquals(List.of(), unit.locals());
        assertEquals(List.of("done"), names(list.row()));
        assertEquals(Set.of("value"), list.itemReads());
    }

    @Test
    void letAsContentOfAChild_isAViewInTheUnitOfTheContent() {
        var body = let(List.of(binding("open", state("tasks"))), div(text(derived("open"))));
        var child = component(root(plan(div(reference("app.Card", content("body", body))))), 0);
        var unit = unitOf(contents(child.arguments()).getFirst());

        assertEquals(List.of("open"), names(unit));
    }

    @Test
    void dependenciesOf_followTheLocalsOfOuterUnits() {
        var open = query(state("tasks"), where(state("filter")));
        var label = new BinaryExpression(new ListSize(derived("open"), AT), BinaryOperator.ADD,
                new MemberExpression("title", read(item("task"), RefFacet.VALUE), AT), AT);
        var row = let(List.of(binding("label", label)), div(text(derived("label"))));
        var unit = plan(let(List.of(binding("open", open)), div(eachOf(derived("open"), row))));

        var locals = Locals.of(unit);

        assertEquals(Set.of("state:tasks", "state:filter", "item:task#value"), locals.dependenciesOf(text(derived("label"))));
        assertEquals(Set.of("state:count"), locals.dependenciesOf(dynamic()));
    }

    @Test
    void localDeclaredTwoTimes_isACompilerError() {
        var unit = plan(div(
                let(List.of(binding("open", state("x"))), div(text(derived("open")))),
                when(let(List.of(binding("open", state("y"))), div(text(derived("open")))), nothing())));

        assertThrows(IllegalStateException.class, () -> Locals.of(unit));
    }

    @Test
    void readOfAnUnknownLocal_isACompilerError() {
        var locals = Locals.of(plan(div(dynamic())));

        assertThrows(IllegalStateException.class, () -> locals.dependenciesOf(derived("open")));
    }

    private static VariableExpression derived(String name) {
        return new VariableExpression(name, VariableKind.DERIVED, AT);
    }

    private static LocalBinding binding(String name, Expression value) {
        return new LocalBinding(name, TypeRef.OBJECT, TypeRef.OBJECT, value, AT);
    }

    private static LetExpression let(List<LocalBinding> bindings, Expression body) {
        return new LetExpression(bindings, body, AT);
    }

    private static List<String> names(UnitPlan unit) {
        return unit.locals().stream().map(LocalPlan::name).toList();
    }
}