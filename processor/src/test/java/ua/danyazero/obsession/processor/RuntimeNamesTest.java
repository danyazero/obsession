package ua.danyazero.obsession.processor;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import ua.danyazero.obsession.generator.js.RuntimeName;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertTrue;

public class RuntimeNamesTest {

    @ParameterizedTest
    @EnumSource(RuntimeName.class)
    void runtime_exportsEveryNameThatTheGeneratorPrints(RuntimeName name) throws IOException {
        var manifest = CodeWriter.readRuntimeManifest();

        assertTrue(manifest.exports(name.export()), manifest.file() + " does not export " + name.export());
    }
}
