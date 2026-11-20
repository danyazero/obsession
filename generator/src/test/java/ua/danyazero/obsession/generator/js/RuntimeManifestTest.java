package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

public class RuntimeManifestTest {

    @Test
    void export_isFoundByItsName() {
        var manifest = new RuntimeManifest("runtime.js", List.of(new RuntimeManifest.Export("signal", "_s")));

        assertEquals(Optional.of(new RuntimeManifest.Export("signal", "_s")), manifest.export("signal"));
        assertEquals(Optional.empty(), manifest.export("effect"));
    }

    static List<Arguments> rejectArguments = List.of(
            argumentSet("no file", null, List.of()),
            argumentSet("file with a path", "js/runtime.js", List.of()),
            argumentSet("file that is not JavaScript", "runtime.css", List.of()),
            argumentSet("name that is not an identifier", "runtime.js", List.of(new RuntimeManifest.Export("start-batch", "_sb"))),
            argumentSet("alias without the underscore", "runtime.js", List.of(new RuntimeManifest.Export("signal", "s"))),
            argumentSet("alias that is only the underscore", "runtime.js", List.of(new RuntimeManifest.Export("signal", "_"))),
            argumentSet("alias with a dollar", "runtime.js", List.of(new RuntimeManifest.Export("signal", "_s$"))),
            argumentSet("name two times", "runtime.js", List.of(new RuntimeManifest.Export("signal", "_s"), new RuntimeManifest.Export("signal", "_s2"))),
            argumentSet("alias two times", "runtime.js", List.of(new RuntimeManifest.Export("signal", "_s"), new RuntimeManifest.Export("start", "_s")))
    );

    @ParameterizedTest
    @FieldSource("rejectArguments")
    void manifestThatTheBundleCannotImport_isRejected(String file, List<RuntimeManifest.Export> exports) {
        assertThrows(IllegalArgumentException.class, () -> new RuntimeManifest(file, exports));
    }
}
