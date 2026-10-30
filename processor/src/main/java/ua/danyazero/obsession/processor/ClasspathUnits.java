package ua.danyazero.obsession.processor;

import ua.danyazero.obsession.blueprint.UnitLookup;
import ua.danyazero.obsession.blueprint.codec.BlueprintCodec;
import ua.danyazero.obsession.blueprint.codec.BlueprintFormatException;
import ua.danyazero.obsession.blueprint.LookupResult;

import javax.annotation.processing.Filer;
import javax.tools.StandardLocation;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.util.HashMap;
import java.util.Map;

public class ClasspathUnits implements UnitLookup {

    private final Filer filer;
    private final Map<String, LookupResult> lookups = new HashMap<>();

    ClasspathUnits(Filer filer) {
        this.filer = filer;
    }

    @Override
    public LookupResult find(String qualifiedName) {
        return lookups.computeIfAbsent(qualifiedName, this::read);
    }

    private LookupResult read(String qualifiedName) {
        try {
            var file = filer.getResource(StandardLocation.CLASS_PATH, "", BlueprintCodec.path(qualifiedName));
            try (var in = file.openInputStream()) {
                return decode(qualifiedName, in.readAllBytes());
            }
        } catch (FileNotFoundException | NoSuchFileException e) {
            return new LookupResult.Missing();
        } catch (IOException e) {
            return new LookupResult.Broken("cannot read the blueprint: " + e.getMessage());
        }
    }

    private LookupResult decode(String qualifiedName, byte[] bytes) {
        try {
            var unit = BlueprintCodec.decode(bytes);
            if (!unit.qualifiedName().equals(qualifiedName)) {
                return new LookupResult.Broken("the file describes " + unit.qualifiedName());
            }

            return new LookupResult.Found(unit);
        } catch (BlueprintFormatException e) {
            return new LookupResult.Broken(e.getMessage());
        }
    }
}
