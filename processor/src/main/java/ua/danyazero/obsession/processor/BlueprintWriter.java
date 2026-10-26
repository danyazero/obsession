package ua.danyazero.obsession.processor;

import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.codec.BlueprintCodec;

import javax.annotation.processing.Filer;
import javax.lang.model.element.TypeElement;
import javax.tools.StandardLocation;
import java.io.IOException;

public class BlueprintWriter {

    private final Filer filer;

    BlueprintWriter(Filer filer) {
        this.filer = filer;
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
    }

}
