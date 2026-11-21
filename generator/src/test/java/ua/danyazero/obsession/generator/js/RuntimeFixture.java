package ua.danyazero.obsession.generator.js;

import java.util.Arrays;

public class RuntimeFixture {
    static final RuntimeManifest MANIFEST = new RuntimeManifest(
            "runtime.4f2a9c1e.js",
            Arrays.stream(RuntimeName.values())
                    .map(RuntimeName::export)
                    .toList()
    );

    private RuntimeFixture() { }
}
