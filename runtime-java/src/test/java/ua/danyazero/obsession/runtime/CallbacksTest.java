package ua.danyazero.obsession.runtime;

import org.junit.jupiter.api.Test;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CallbacksTest {

    @Test
    void none_isACallbackWithAnyParameters() {
        assertDoesNotThrow(() -> ((Runnable) Callbacks::none).run());
        assertDoesNotThrow(() -> ((IntConsumer) Callbacks::none).accept(1));
        assertDoesNotThrow(() -> ((BiConsumer<String, String[]>) Callbacks::none).accept(null, null));
    }

    @Test
    void unavailable_givesNoValue() {
        assertThrows(UnsupportedOperationException.class, () -> ((IntSupplier) Callbacks::unavailable).getAsInt());
        assertThrows(UnsupportedOperationException.class, () -> ((Function<String, Integer>) Callbacks::unavailable).apply("a"));
    }
}
