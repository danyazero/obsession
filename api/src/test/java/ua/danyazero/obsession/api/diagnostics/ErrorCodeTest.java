package ua.danyazero.obsession.api.diagnostics;

import org.junit.jupiter.api.Test;

import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;

import static org.junit.jupiter.api.Assertions.*;

class ErrorCodeTest {

    @Test
    void valueUnsupportedId() {
        assertEquals("OBS-VALUE-UNSUPPORTED", ErrorCode.VALUE_UNSUPPORTED.id());
    }

    @Test
    void valueUnsupportedFormatSubstitutesArgument() {
        String message = ErrorCode.VALUE_UNSUPPORTED.format("a lambda");

        assertTrue(message.startsWith("OBS-VALUE-UNSUPPORTED: a lambda cannot be written where a value is expected."),
                message);
        assertFalse(message.contains("%s"), message);
    }

    @Test
    void idIsDerivedFromConstantName() {
        for (ErrorCode code : ErrorCode.values()) {
            assertEquals("OBS-" + code.name().replace('_', '-'), code.id());
        }
    }

    @Test
    void idHasNoUnderscoresAndKeepsPrefix() {
        for (ErrorCode code : ErrorCode.values()) {
            assertTrue(code.id().startsWith("OBS-"), code.id());
            assertTrue(code.id().indexOf('_') < 0, code.id());
        }
    }

    @Test
    void idsAreUnique() {
        long distinct = java.util.Arrays.stream(ErrorCode.values())
                .map(ErrorCode::id)
                .distinct()
                .count();
        assertEquals(ErrorCode.values().length, distinct);
    }
}
