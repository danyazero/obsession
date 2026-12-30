package ua.danyazero.obsession.generator.names;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class PageFilesTest {

    @Test
    void stylesheet_isOptional() {
        assertFalse(new PageFiles("k3f9a.1a2b3c4d.js", "runtime.4f2a9c1e.js", List.of(), null).hasStylesheet());
        assertTrue(new PageFiles("k3f9a.1a2b3c4d.js", "runtime.4f2a9c1e.js", List.of(), "k3f9a.9e8d7c6b.css").hasStylesheet());
    }

    static List<Arguments> rejectArguments = List.of(
            argumentSet("no bundle", null, "runtime.4f2a9c1e.js", null),
            argumentSet("empty runtime", "k3f9a.1a2b3c4d.js", "", null),
            argumentSet("bundle with a path", "js/k3f9a.1a2b3c4d.js", "runtime.4f2a9c1e.js", null),
            argumentSet("runtime that goes up", "k3f9a.1a2b3c4d.js", "../runtime.js", null),
            argumentSet("stylesheet with a quote", "k3f9a.1a2b3c4d.js", "runtime.4f2a9c1e.js", "a\".css")
    );

    @ParameterizedTest
    @FieldSource("rejectArguments")
    void fileThatIsNotAPlainName_isRejected(String bundle, String runtime, String stylesheet) {
        assertThrows(IllegalArgumentException.class, () -> new PageFiles(bundle, runtime, List.of(), stylesheet));
    }
}
