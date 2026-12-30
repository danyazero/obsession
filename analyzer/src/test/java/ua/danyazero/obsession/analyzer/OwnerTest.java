package ua.danyazero.obsession.analyzer;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.JsExport;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.action.Action;
import ua.danyazero.obsession.blueprint.action.ActionResult;
import ua.danyazero.obsession.blueprint.action.ActionVariable;
import ua.danyazero.obsession.blueprint.action.CodePart.Text;
import ua.danyazero.obsession.blueprint.action.CodePart.Variable;
import ua.danyazero.obsession.blueprint.expression.SharedConstant;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OwnerTest {

    private static final ActionVariable REPO = new ActionVariable("repo", TypeRef.declared("app", "Repo"));

    @Test
    void sameActionTwice_isKeptOnce() {
        var owner = new Owner("app.Home", true);

        owner.addAction(save("add$k3f9a2", new Position(3, 5), "1"));
        owner.addAction(save("add$k3f9a2", new Position(4, 5), "1"));

        assertEquals(1, owner.actions().size());
    }

    @Test
    void otherActionWithTheSameName_isRefused() {
        var owner = new Owner("app.Home", true);
        owner.addAction(save("add$k3f9a2", new Position(3, 5), "1"));

        var thrown = assertThrows(IllegalStateException.class, () -> owner.addAction(save("add$k3f9a2", new Position(4, 5), "2")));

        assertEquals("The actions at " + new Position(3, 5) + " and " + new Position(4, 5)
                + " of app.Home are different, but both have the name add$k3f9a2", thrown.getMessage());
    }

    @Test
    void sharedConstantThatIsReadTwice_isKeptOnce_butEachReadKeepsItsPosition() {
        var owner = new Owner("app.Home", true);
        var first = new SharedConstant("app.Forms", "EMAIL", new Position(3, 5));
        var second = new SharedConstant("app.Forms", "EMAIL", new Position(4, 5));

        assertSame(first, owner.useConstant(first));
        assertSame(second, owner.useConstant(second));

        assertEquals(List.of(first), owner.sharedConstants());
    }

    @Test
    void functionThatIsCalledTwoTimes_isKeptOnce_inTheOrderOfTheFirstUse() {
        var owner = new Owner("app.Home", true);
        var valid = new JsExport("acme/forms.js", "valid");
        var draw = new JsExport("acme/charts.js", "draw");

        owner.useFunction(valid);
        owner.useFunction(draw);
        assertSame(valid, owner.useFunction(valid));

        assertEquals(List.of(valid, draw), owner.functions());
    }

    private static Action save(String name, Position position, String value) {
        return new Action(name, position, List.of(REPO), List.of(), List.of(new Variable("repo"), new Text(".save(" + value + ")")),
                null, ActionResult.NONE);
    }
}
