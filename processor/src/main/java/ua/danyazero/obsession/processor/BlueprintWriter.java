package ua.danyazero.obsession.processor;

import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.codec.BlueprintCodec;

import javax.annotation.processing.Filer;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import javax.tools.StandardLocation;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public class BlueprintWriter {
    static final String MARKER_SUFFIX = "$$Blueprint";

    private final Filer filer;
    private final Elements elements;

    BlueprintWriter(Filer filer, Elements elements) {
        this.filer = filer;
        this.elements = elements;
    }

    void write(TypeElement type, Unit unit) throws IOException {
        var bytes = BlueprintCodec.encode(unit);
        var file = filer.createResource(
                StandardLocation.CLASS_OUTPUT,
                "",
                BlueprintCodec.path(unit.qualifiedName()),
                type
        );
        try (var out = file.openOutputStream()) {
            out.write(bytes);
        }

        writeMarker(type, hash(bytes));
    }

    private void writeMarker(TypeElement type, String hash) throws IOException {
        var source = filer.createSourceFile(type.getQualifiedName() + MARKER_SUFFIX, type);
        try (var out = source.openWriter()) {
            var pkg = elements.getPackageOf(type);
            if (!pkg.isUnnamed()) out.write("package " + pkg.getQualifiedName() + "; \n\n");
            out.write("@ua.danyazero.obsession.api.BlueprintHash(\"" + hash + "\")\n");
            out.write("final class " + type.getSimpleName() + MARKER_SUFFIX + " { }\n");
        }
    }

    private static String hash(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", e);
        }
    }
}
