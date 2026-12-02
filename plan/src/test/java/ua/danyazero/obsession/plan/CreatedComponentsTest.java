package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.TagKind;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class CreatedComponentsTest {

    private static final LiteralExpression VALUE = new LiteralExpression(true, LiteralKind.BOOLEAN, Position.NONE);

    @Test
    void componentInTheUnitOfAComponent_isNotCreated() {
        var plans = Map.of(
                "app.Home", component("app.Home", div(child("app.Card", 0))),
                "app.Card", component("app.Card", div()));

        assertEquals(Set.of(), CreatedComponents.of(plans));
    }

    @Test
    void componentInABranch_isCreated_andSoAreTheComponentsInIt() {
        var plans = Map.of(
                "app.Home", component("app.Home", div(show(0, branch(child("app.Card", 0)), branch()))),
                "app.Card", component("app.Card", div(child("app.Icon", 0))),
                "app.Icon", component("app.Icon", div()));

        assertEquals(Set.of("app.Card", "app.Icon"), CreatedComponents.of(plans));
    }

    @Test
    void componentOfARow_ofAnEmptyView_andOfASlotContentInABranch_isCreated() {
        var row = new UnitPlan("app.Home", UnitKind.ITEM, List.of(new RowComponent("app.Row", List.of())));
        var empty = new UnitPlan("app.Home", UnitKind.EMPTY, List.of(child("app.Empty", 0)));
        var content = new FragmentContent("body", new BoundaryId(1), new UnitPlan("app.Home", UnitKind.SLOT, List.of(child("app.Icon", 0))));
        var plans = Map.of(
                "app.Home", component("app.Home", div(
                        new ListPlan(new BoundaryId(0), VALUE, "item", "app.Item", new ListKey.Field("id"), Set.of(), row, empty),
                        show(1, branch(new ComponentPlan("app.Card", new BoundaryId(0), List.of(new ViewArgument("app.View", List.of(content))))), branch()))),
                "app.Row", component("app.Row", div()),
                "app.Empty", component("app.Empty", div()),
                "app.Card", component("app.Card", div()),
                "app.Icon", component("app.Icon", div()));

        assertEquals(Set.of("app.Row", "app.Empty", "app.Card", "app.Icon"), CreatedComponents.of(plans));
    }

    @Test
    void slotContentInTheUnitOfAComponent_createsItsComponents() {
        var content = new FragmentContent("body", new BoundaryId(1), new UnitPlan("app.Home", UnitKind.SLOT, List.of(child("app.Icon", 0))));
        var plans = Map.of(
                "app.Home", component("app.Home", div(new ComponentPlan("app.Card", new BoundaryId(0), List.of(new ViewArgument("app.View", List.of(content)))))),
                "app.Card", component("app.Card", div()),
                "app.Icon", component("app.Icon", div()));

        assertEquals(Set.of("app.Icon"), CreatedComponents.of(plans));
    }

    @Test
    void createdComponentOutsideTheClosure_isRejected() {
        var plans = Map.of("app.Home", component("app.Home", div(show(0, branch(child("app.Gone", 0)), branch()))));

        assertThrows(IllegalArgumentException.class, () -> CreatedComponents.of(plans));
    }

    private static UnitPlan component(String owner, PlanNode root) {
        return new UnitPlan(owner, UnitKind.COMPONENT, List.of(root));
    }

    private static UnitPlan branch(PlanNode... roots) {
        return new UnitPlan("app.Home", UnitKind.BRANCH, List.of(roots));
    }

    private static ShowPlan show(int id, UnitPlan whenTrue, UnitPlan whenFalse) {
        return new ShowPlan(new BoundaryId(id), VALUE, whenTrue, whenFalse);
    }

    private static ComponentPlan child(String name, int id) {
        return new ComponentPlan(name, new BoundaryId(id), List.of());
    }

    private static PlainElement div(PlanNode... children) {
        return new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(children));
    }
}
