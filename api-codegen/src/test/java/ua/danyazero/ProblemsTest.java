package ua.danyazero;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class ProblemsTest {

    private final Problems problems = new Problems();

    @Test
    void empty_hasNoErrors_andPrintsNothing() {
        assertFalse(problems.hasErrors());
        assertEquals("", printed());
    }

    @Test
    void error_isAnError() {
        problems.error("styles.yaml", "boom");

        assertTrue(problems.hasErrors());
    }

    @Test
    void warning_isNotAnError() {
        problems.warning("styles.yaml", "careful");

        assertFalse(problems.hasErrors());
    }

    @Test
    void warningFollowedByError_isAnError() {
        problems.warning("styles.yaml", "careful");
        problems.error("styles.yaml", "boom");

        assertTrue(problems.hasErrors());
    }

    @Test
    void printTo_formatsSourceAndSeverity() {
        problems.error("styles.yaml", "boom");
        problems.warning("attributes.yaml", "careful");

        assertEquals(
            line("styles.yaml", "ERROR", "boom") + line("attributes.yaml", "WARNING", "careful"),
            printed());
    }

    @Test
    void printTo_keepsInsertionOrder() {
        problems.warning("a.yaml", "first");
        problems.error("b.yaml", "second");
        problems.warning("c.yaml", "third");

        assertEquals(
            line("a.yaml", "WARNING", "first")
                + line("b.yaml", "ERROR", "second")
                + line("c.yaml", "WARNING", "third"),
            printed());
    }

    private String printed() {
        var buffer = new ByteArrayOutputStream();
        problems.printTo(new PrintStream(buffer, true, StandardCharsets.UTF_8));

        return buffer.toString(StandardCharsets.UTF_8);
    }

    private static String line(String source, String severity, String message) {
        return source + " " + severity + ": " + message + System.lineSeparator();
    }
}
