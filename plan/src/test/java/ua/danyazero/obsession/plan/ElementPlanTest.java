package ua.danyazero.obsession.plan;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.AttributeKind;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.EnumConstantExpression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.TagKind;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static ua.danyazero.obsession.plan.Views.*;

public class ElementPlanTest {


    @Test
    void voidElement_cannotHaveChildren() {
        var error = assertThrows(IllegalArgumentException.class,
                () -> new PlainElement("br", TagKind.VOID, List.of(), List.of(), List.of(new StaticText(lit("a")))));

        assertTrue(error.getMessage().contains("<br>"), error.getMessage());
    }

    @Test
    void boundVoidElement_cannotHaveChildrenOrABoundText() {
        assertThrows(IllegalArgumentException.class, () -> new BoundElement("input", TagKind.VOID, new Address(0), List.of(), List.of(click()), List.of(), null, List.of(new StaticText(lit("a"))), null));
        assertThrows(IllegalArgumentException.class, () -> new BoundElement("input", TagKind.VOID, new Address(0), List.of(), List.of(), List.of(), null, List.of(), state("count")));
    }

    @Test
    void voidElement_withAttributesOnly_isPermitted() {
        assertDoesNotThrow(() -> new BoundElement("input", TagKind.VOID, new Address(0),
                List.of(attribute("value", state("text"))), List.of(), List.of(), null, List.of(), null));
    }

    @Test
    void constantBooleanAttribute_isABooleanLiteral() {
        var text = new Attribute("hidden", "hidden", lit("yes"), AttributeKind.BOOLEAN, AT);

        assertThrows(IllegalArgumentException.class, () -> new PlainElement("div", TagKind.NORMAL, List.of(text), List.of(), List.of()));
        assertDoesNotThrow(() -> new PlainElement("div", TagKind.NORMAL,
                List.of(new Attribute("hidden", "hidden", flag(false), AttributeKind.BOOLEAN, AT)), List.of(), List.of()));
        assertDoesNotThrow(() -> new BoundElement("div", TagKind.NORMAL, new Address(0),
                List.of(new Attribute("hidden", "hidden", state("hidden"), AttributeKind.BOOLEAN, AT)), List.of(), List.of(), null, List.of(), null));
    }

    @Test
    void textOfAConstant_isWhatJavaWrites() {
        assertEquals("a", Constant.text(lit("a")));
        assertEquals("42", Constant.text(new LiteralExpression(42, LiteralKind.INT, AT)));
        assertEquals("OPEN", Constant.text(new EnumConstantExpression("app.State", "OPEN", AT)));
        assertNull(Constant.text(nothing()));
        assertThrows(IllegalArgumentException.class, () -> Constant.text(state("count")));
    }

    @Test
    void isTrue_onlyForTheLiteralTrue() {
        assertTrue(Constant.isTrue(flag(true)));
        assertFalse(Constant.isTrue(flag(false)));
        assertFalse(Constant.isTrue(lit("true")));
    }

    private static LiteralExpression flag(boolean value) {
        return new LiteralExpression(value, LiteralKind.BOOLEAN, AT);
    }
}
