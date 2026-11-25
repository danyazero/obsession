package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.plan.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.linker.Blueprints.*;

public class ShowsTest {

    private static final VariableExpression OPEN = new VariableExpression("open", VariableKind.STATE, at(4));
    private static final LiteralExpression NOTHING = new LiteralExpression(null, LiteralKind.NULL, at(4));

    @Test
    void branchThatIsAReactiveComponent_staysAReference_inItsOwnUnit() {
        var result = Linker.link("app.Home", source(
                component("app.Home", when(ref("app.Form", 5), NOTHING)),
                stateful("app.Form")));

        assertEquals(List.of(), result.problems());
        assertTrue(result.views().containsKey("app.Form"));

        var form = assertInstanceOf(ComponentPlan.class, showOf(result).whenTrue().roots().getFirst());
        assertEquals("app.Form", form.qualifiedName());
        assertEquals(new BoundaryId(0), form.id());
    }

    @Test
    void branchThatIsAComponentWithoutState_isPlacedIntoTheBranch() {
        var result = Linker.link("app.Home", source(
                component("app.Home", when(ref("app.Badge", 5), NOTHING)),
                component("app.Badge", text(lit("new")))));

        assertEquals(List.of(), result.problems());
        assertFalse(result.views().containsKey("app.Badge"));
        assertInstanceOf(PlainElement.class, showOf(result).whenTrue().roots().getFirst());
    }

    @Test
    void conditionInTheComponentPassedAsContent_isPlannedInTheUnitOfThatContent() {
        var result = Linker.link("app.Home", source(
                component("app.Home", ref("app.Panel", 5, arg("body", when(div(), NOTHING)))),
                stateful("app.Panel", slot("body"))));

        assertEquals(List.of(), result.problems());

        var panel = (ComponentPlan) ((ElementPlan) result.planOf("app.Home").roots().getFirst()).children().getFirst();
        var body = (FragmentContent) ((ViewArgument) panel.arguments().getFirst()).contents().getFirst();
        assertInstanceOf(ShowPlan.class, body.unit().roots().getFirst());
    }

    private static ConditionExpression when(Expression whenTrue, Expression whenFalse) {
        return new ConditionExpression(OPEN, whenTrue, whenFalse, at(4));
    }

    private static ShowPlan showOf(LinkResult result) {
        return assertInstanceOf(ShowPlan.class,
                assertInstanceOf(ElementPlan.class, result.planOf("app.Home").roots().getFirst()).children().getFirst());
    }
}
