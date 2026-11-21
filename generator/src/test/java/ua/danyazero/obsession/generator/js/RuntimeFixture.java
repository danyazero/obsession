package ua.danyazero.obsession.generator.js;

import java.util.List;

public class RuntimeFixture {
    static final RuntimeManifest MANIFEST = new RuntimeManifest("runtime.4f2a9c1e.js", List.of(
            new RuntimeManifest.Export("signal", "_s"),
            new RuntimeManifest.Export("effect", "_e"),
            new RuntimeManifest.Export("startBatch", "_sb"),
            new RuntimeManifest.Export("endBatch", "_eb"),
            new RuntimeManifest.Export("setValue", "_set"),
            new RuntimeManifest.Export("preStep", "_pre"),
            new RuntimeManifest.Export("postStep", "_post"),
            new RuntimeManifest.Export("formatDouble", "_fd"),
            new RuntimeManifest.Export("query", "_q"),
            new RuntimeManifest.Export("where", "_where"),
            new RuntimeManifest.Export("sortedBy", "_sortedBy"),
            new RuntimeManifest.Export("reversed", "_reversed"),
            new RuntimeManifest.Export("template", "_t"),
            new RuntimeManifest.Export("descriptor", "_d"),
            new RuntimeManifest.Export("listen", "_l"),
            new RuntimeManifest.Export("text", "_tx"),
            new RuntimeManifest.Export("property", "_pr"),
            new RuntimeManifest.Export("styleValue", "_sv"),
            new RuntimeManifest.Export("delegateEvents", "_de"),
            new RuntimeManifest.Export("start", "_go")
    ));

    private RuntimeFixture() { }
}
