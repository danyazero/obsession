package ua.danyazero.obsession.linker;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.expression.EventAttribute;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ua.danyazero.obsession.linker.Blueprints.at;

public class ExpressionMapperTest {

    private static final Expression ONE = new LiteralExpression(1, LiteralKind.INT, at(1));
    private static final Expression TWO = new LiteralExpression(2, LiteralKind.INT, at(1));

    @Test
    void event_keepsItsNamesAndFlag_whenTheHandlerIsReplaced() {
        var delegated = new EventAttribute("onclick", "click", true, ONE, at(1));
        var direct = new EventAttribute("onfocus", "focus", false, ONE, at(1));

        var mappedDelegated = (EventAttribute) ExpressionMapper.map(delegated, it -> it == ONE ? TWO : it);
        var mappedDirect = (EventAttribute) ExpressionMapper.map(direct, it -> it == ONE ? TWO : it);

        assertEquals(TWO, mappedDelegated.handler());
        assertEquals("click", mappedDelegated.jsName());
        assertTrue(mappedDelegated.delegated());
        assertEquals(TWO, mappedDirect.handler());
        assertFalse(mappedDirect.delegated());
    }
}
