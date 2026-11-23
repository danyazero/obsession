package ua.danyazero.obsession.generator.js;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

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

    @Test
    void from_readsTheFileAndTheExports_andIgnoresOtherKeys() throws IOException {
        var manifest = RuntimeManifest.from(properties("""
                file=runtime.4f2a9c1e.js
                version=2
                exports=endBatch,signal
                """));

        assertEquals(new RuntimeManifest("runtime.4f2a9c1e.js", List.of("endBatch", "signal")), manifest);
    }

    @Test
    void from_readsARuntimeWithoutExports() throws IOException {
        var manifest = RuntimeManifest.from(properties("file=runtime.js\nexports=\n"));

        assertEquals(List.of(), manifest.exports());
    }

    static List<Arguments> fromRejectArguments = List.of(
            argumentSet("no file", "exports=signal"),
            argumentSet("no exports", "file=runtime.js"),
            argumentSet("empty name between commas", "file=runtime.js\nexports=signal,,effect"),
            argumentSet("name with a space", "file=runtime.js\nexports=signal, effect")
    );

    @ParameterizedTest
    @FieldSource("fromRejectArguments")
    void manifestThatIsNotValid_isRejected(String text) throws IOException {
        var properties = properties(text);

        assertThrows(IllegalArgumentException.class, () -> RuntimeManifest.from(properties));
    }

    private static Properties properties(String text) throws IOException {
        var properties = new Properties();
        properties.load(new StringReader(text));

        return properties;
    }

}
