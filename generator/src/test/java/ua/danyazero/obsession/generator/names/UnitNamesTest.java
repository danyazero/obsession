package ua.danyazero.obsession.generator.names;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.TagKind;
import ua.danyazero.obsession.plan.*;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class UnitNamesTest {

    private static final LiteralExpression VALUE = new LiteralExpression(true, LiteralKind.BOOLEAN, Position.NONE);

    @Test
    void componentWithoutNestedUnits_hasOneName() {
        var component = unit(UnitKind.COMPONENT, div());

        assertEquals(List.of(new NamedUnit(UnitName.of("abc234"), component)), UnitNames.of("abc234", component));
    }

    @Test
    void eachNestedUnit_getsTheNameOfItsPath() {
        var row = unit(UnitKind.ITEM, div(show(0, unit(UnitKind.BRANCH, div()), unit(UnitKind.BRANCH))));
        var component = unit(UnitKind.COMPONENT, div(
                show(0, unit(UnitKind.BRANCH, div()), unit(UnitKind.BRANCH)),
                list(1, row, unit(UnitKind.EMPTY, div())),
                list(2, unit(UnitKind.ITEM, div()), null)));

        assertEquals(List.of("abc234", "abc234_t0", "abc234_f0", "abc234_i1", "abc234_i1_t0", "abc234_i1_f0", "abc234_e1", "abc234_i2"),
                names(UnitNames.of("abc234", component)));
    }

    @Test
    void fragmentGivenToASlot_isAUnitOfTheCaller_andTextIsNot() {
        var child = new ComponentPlan("app.Card", new BoundaryId(0), List.of(
                view(new FragmentContent("header", new BoundaryId(1), unit(UnitKind.SLOT, div()))),
                view(new TextContent("footer", new BoundaryId(2), VALUE))));

        assertEquals(List.of("abc234", "abc234_s1"), names(UnitNames.of("abc234", unit(UnitKind.COMPONENT, div(child)))));
    }

    @Test
    void fragmentGivenToTheComponentOfARow_isAUnitOfTheRow() {
        var row = unit(UnitKind.ITEM, new RowComponent("app.Card", List.of(
                view(new FragmentContent("body", new BoundaryId(0), unit(UnitKind.SLOT, div()))))));

        assertEquals(List.of("abc234", "abc234_i0", "abc234_i0_s0"),
                names(UnitNames.of("abc234", unit(UnitKind.COMPONENT, div(list(0, row, null))))));
    }

    @Test
    void namesStartOnlyAtTheUnitOfAComponent() {
        assertThrows(IllegalArgumentException.class, () -> UnitNames.of("abc234", unit(UnitKind.SLOT, div())));
    }

    private static List<String> names(List<NamedUnit> units) {
        return units.stream().map(it -> it.name().value()).toList();
    }

    private static UnitPlan unit(UnitKind kind, PlanNode... roots) {
        return new UnitPlan("app.Home", kind, List.of(roots));
    }

    private static PlainElement div(PlanNode... children) {
        return new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(children));
    }

    private static ShowPlan show(int id, UnitPlan whenTrue, UnitPlan whenFalse) {
        return new ShowPlan(new BoundaryId(id), VALUE, whenTrue, whenFalse);
    }

    private static ListPlan list(int id, UnitPlan row, UnitPlan empty) {
        return new ListPlan(new BoundaryId(id), VALUE, "item", "id", Set.of(), row, empty);
    }

    private static ViewArgument view(ContentPlan content) {
        return new ViewArgument("app.View", List.of(content));
    }

}
