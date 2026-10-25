package ua.danyazero.obsession.blueprint.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class ProblemTest {
    
    @Test
    void message_formatsTheTemplateWithArgs() {
        var problem = new Problem(ErrorCode.LINK_UNIT_FORMAT, List.of("app.Badge", "bad tag"),
                Severity.ERROR, List.of());

        assertTrue(problem.message().contains("app.Badge"));
        assertTrue(problem.message().startsWith("OBS-LINK-UNIT-FORMAT"));
    }

    @Test
    void lists_areCopied() {
        var args = new ArrayList<>(List.of("x"));
        var problem = new Problem(ErrorCode.LINK_UNIT_FORMAT, args, Severity.ERROR, List.of());
        args.add("y");

        assertEquals(List.of("x"), problem.args());
    }
	
}