package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.TagKind;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.plan.*;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class UnitPartsTest {

    private static final Position AT = Position.NONE;

    @Test
    void elements_areInTheOrderOfTheirAddresses_withoutTheElementsOfNestedUnits() {
        var unit = component(new PlainElement("main", TagKind.NORMAL, List.of(), List.of(), List.of(
                bound(1),
                new ComponentPlan("app.Panel", new BoundaryId(0), List.of(
                        view(new FragmentContent("body", new BoundaryId(1), new UnitPlan("app.Home", UnitKind.SLOT, List.of(bound(0))))))),
                list(2),
                bound(0))));

        var parts = UnitParts.of(unit);

        assertEquals(List.of(new Address(0), new Address(1)), parts.elements().stream().map(BoundElement::address).toList());
        assertEquals("col", parts.children());
    }

    static List<Arguments> childrenArguments = List.of(
            argumentSet("no child boundary", component(bound(0)), ""),
            argumentSet("component", component(div(new ComponentPlan("app.Logo", new BoundaryId(0), List.of()))), "c"),
            argumentSet("list", component(div(list(0))), "l"),
            argumentSet("condition", component(div(show(0))), "s"),
            argumentSet("dynamic text", component(div(new BoundaryText(new BoundaryId(0), state("title")))), "t"),
            argumentSet("text content of a slot", component(div(new ComponentPlan("app.Panel", new BoundaryId(0), List.of(
                    view(new TextContent("label", new BoundaryId(1), state("title"))))))), "co"),
            argumentSet("content of a row component", new UnitPlan("app.Home", UnitKind.ITEM, List.of(new RowComponent("app.Row", List.of(
                    view(new TextContent("label", new BoundaryId(0), state("title"))))))), "o"),
            argumentSet("slot of a wrapper", component(div(new SlotPlan("body", 0))), ""),
            argumentSet("all in the order of id", component(div(show(2), new BoundaryText(new BoundaryId(0), state("title")), list(1))), "tls")
    );

    @ParameterizedTest
    @FieldSource("childrenArguments")
    void children_holdOneCharacterForEachBoundary(UnitPlan unit, String children) {
        assertEquals(children, UnitParts.of(unit).children());
    }

    static List<Arguments> rejectArguments = List.of(
            argumentSet("address after a gap", component(bound(1))),
            argumentSet("address two times", component(div(bound(0), bound(0)))),
            argumentSet("id after a gap", component(div(list(1)))),
            argumentSet("id two times", component(div(list(0), show(0))))
    );

    @ParameterizedTest
    @FieldSource("rejectArguments")
    void numbersThatAreNotZeroToN_areRejected(UnitPlan unit) {
        assertThrows(IllegalArgumentException.class, () -> UnitParts.of(unit));
    }

    @Test
    void boundaries_areInTheOrderOfTheirIds() {
        var first = new BoundaryText(new BoundaryId(0), state("title"));
        var second = list(1);
        var third = new ComponentPlan("app.Logo", new BoundaryId(2), List.of());
        var unit = component(div(third, second, first));

        assertEquals(List.of(first, second, third), UnitParts.of(unit).boundaries());
    }

    private static UnitPlan component(PlanNode root) {
        return new UnitPlan("app.Home", UnitKind.COMPONENT, List.of(root));
    }

    private static PlainElement div(PlanNode... children) {
        return new PlainElement("div", TagKind.NORMAL, List.of(), List.of(), List.of(children));
    }

    private static BoundElement bound(int address) {
        return new BoundElement("span", TagKind.NORMAL, new Address(address), List.of(), List.of(), List.of(), null, List.of(), state("title"));
    }

    private static ListPlan list(int id) {
        return new ListPlan(new BoundaryId(id), state("tasks"), "task", TypeRef.declared("app", "Task"), new ListKey.Field("id"), Set.of(),
                new UnitPlan("app.Home", UnitKind.ITEM, List.of(bound(0))));
    }

    private static ShowPlan show(int id) {
        return new ShowPlan(new BoundaryId(id), state("open"),
                new UnitPlan("app.Home", UnitKind.BRANCH, List.of(bound(0))),
                new UnitPlan("app.Home", UnitKind.BRANCH, List.of()));
    }

    private static VariableExpression state(String name) {
        return new VariableExpression(name, VariableKind.STATE, AT);
    }

    private static ViewArgument view(ContentPlan content) {
        return new ViewArgument(TypeRef.declared("app", "View"), List.of(content));
    }

}
