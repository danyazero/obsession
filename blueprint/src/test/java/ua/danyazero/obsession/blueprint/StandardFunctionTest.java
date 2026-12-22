package ua.danyazero.obsession.blueprint;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.lang.reflect.Modifier;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

class StandardFunctionTest {

    @ParameterizedTest
    @EnumSource(StandardFunction.class)
    void function_isAPublicMethodOfItsOwner_andItsArityCountsTheReceiverOfAnInstanceMethod(StandardFunction function) {
        var method = assertDoesNotThrow(() -> function.owner().getMethod(function.method(), function.parameters().toArray(Class<?>[]::new)));
        var receiver = Modifier.isStatic(method.getModifiers()) ? 0 : 1;

        assertEquals(method.getParameterCount() + receiver, function.arity());
    }

    @Test
    void signature_hasTheSimpleNamesOfTheParameters() {
        assertEquals("length()", StandardFunction.STRING_LENGTH.signature());
        assertEquals("contains(CharSequence)", StandardFunction.STRING_CONTAINS.signature());
        assertEquals("equals(Object)", StandardFunction.STRING_EQUALS.signature());
    }
}
