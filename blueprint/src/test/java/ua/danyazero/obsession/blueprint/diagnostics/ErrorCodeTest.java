package ua.danyazero.obsession.blueprint.diagnostics;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Set;

import org.junit.jupiter.api.Test;

class ErrorCodeTest {
    
    @Test
    void ids_areUniqueAndPrefixed() {
        var ids = Arrays.stream(ErrorCode.values()).map(ErrorCode::id).toList();

        assertEquals(ids.size(), Set.copyOf(ids).size());
        ids.forEach(id -> assertTrue(id.startsWith("OBS-")));
    }

    @Test
    void format_acceptsFiveArgumentsForEveryCode() {
        for (var code : ErrorCode.values())
            assertDoesNotThrow(() -> code.format("a", "b", "c", "d", "e"), code.name());
    }
	
}