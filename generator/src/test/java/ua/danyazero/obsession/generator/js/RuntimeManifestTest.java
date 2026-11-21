package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class RuntimeManifestTest {

    @Test
    void exports_tellsIfTheRuntimeHasTheName() {
        var manifest = new RuntimeManifest("runtime.js", List.of("signal"));

        assertTrue(manifest.exports("signal"));
        assertFalse(manifest.exports("effect"));
    }

    static List<Arguments> rejectArguments = List.of(
            argumentSet("no file", null, List.of()),
            argumentSet("file with a path", "js/runtime.js", List.of()),
            argumentSet("file that is not JavaScript", "runtime.css", List.of()),
            argumentSet("name that is not an identifier", "runtime.js", List.of("start-batch")),
            argumentSet("name with a dollar", "runtime.js", List.of("signal$")),
            argumentSet("name two times", "runtime.js", List.of("signal", "signal"))
    );

    @ParameterizedTest
    @FieldSource("rejectArguments")
    void manifestThatTheBundleCannotImport_isRejected(String file, List<String> exports) {
        assertThrows(IllegalArgumentException.class, () -> new RuntimeManifest(file, exports));
    }
}
