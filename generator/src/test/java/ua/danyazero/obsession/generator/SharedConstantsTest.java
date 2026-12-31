package ua.danyazero.obsession.generator;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.HeadNode;
import ua.danyazero.obsession.blueprint.expression.SharedConstant;
import ua.danyazero.obsession.blueprint.expression.TextNode;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SharedConstantsTest {

    private static final SharedConstant EMAIL = new SharedConstant("app.Forms", "EMAIL", new Position(3, 5));
    private static final SharedConstant SAME_EMAIL = new SharedConstant("app.Forms", "EMAIL", new Position(9, 1));
    private static final SharedConstant TITLE = new SharedConstant("app.Titles", "HOME", new Position(4, 5));

    @Test
    void constantsOfTheComponents_areGivenOneTime_inTheOrderOfTheirKeys() {
        assertEquals(List.of(EMAIL, TITLE), SharedConstants.of(List.of(component(TITLE, EMAIL), component(), component(SAME_EMAIL))));
    }

    @Test
    void constantsOfTheHead_areFoundInItsExpressions() {
        var text = new BinaryExpression(TITLE, BinaryOperator.ADD, new BinaryExpression(EMAIL, BinaryOperator.ADD, SAME_EMAIL, Position.NONE), Position.NONE);

        assertEquals(List.of(EMAIL, TITLE), SharedConstants.of(new HeadNode(List.of(new TextNode(text, Position.NONE)), Position.NONE)));
    }

    private static ComponentBlueprint component(SharedConstant... constants) {
        return new ComponentBlueprint("app.Home", "Home", "Home.java", false, null, null,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(constants), List.of(), List.of(), null);
    }
}
