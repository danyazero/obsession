package ua.danyazero.obsession.blueprint.expression;

import org.junit.jupiter.api.Test;
import ua.danyazero.obsession.blueprint.Position;

import static org.junit.jupiter.api.Assertions.*;

public class SharedConstantTest {

    @Test
    void constant_isNotReactive_andCanBeNull() {
        var constant = new SharedConstant("app.Forms", "EMAIL", Position.NONE);

        assertFalse(constant.isReactive());
        assertFalse(constant.isNeverNull());
    }

    @Test
    void key_hasTheClassAndTheField() {
        assertEquals("app.Forms#EMAIL", new SharedConstant("app.Forms", "EMAIL", Position.NONE).key());
    }
}
