package ua.danyazero.obsession.processor;

import ua.danyazero.obsession.blueprint.codec.BlueprintCodec;
import ua.danyazero.obsession.blueprint.codec.BlueprintFormatException;
import ua.danyazero.obsession.linker.Lookup;

import javax.annotation.processing.Filer;
import javax.tools.StandardLocation;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.util.HashMap;
import java.util.Map;

public class ClasspathUnits {

    private final Filer filer;
    private final Map<String, Lookup> lookups = new HashMap<>();

    ClasspathUnits(Filer filer) {
        this.filer = filer;
    }

    Lookup find(String qualifiedName) {
        return lookups.computeIfAbsent(qualifiedName, this::read);
    }

    private Lookup read(String qualifiedName) {
        try {
            var file = filer.getResource(StandardLocation.CLASS_PATH, "", BlueprintCodec.path(qualifiedName));
            try (var in = file.openInputStream()) {
                return decode(qualifiedName, in.readAllBytes());
            }
        } catch (FileNotFoundException | NoSuchFileException e) {
            return new Lookup.Missing();
        } catch (IOException e) {
            return new Lookup.Broken("cannot read the blueprint: " + e.getMessage());
        }
    }

    private Lookup decode(String qualifiedName, byte[] bytes) {
        try {
            var unit = BlueprintCodec.decode(bytes);
            if (!unit.qualifiedName().equals(qualifiedName)) {
                return new Lookup.Broken("the file describes " + unit.qualifiedName());
            }

            return new Lookup.Found(unit);
        } catch (BlueprintFormatException e) {
            return new Lookup.Broken(e.getMessage());
        }
    }
}
