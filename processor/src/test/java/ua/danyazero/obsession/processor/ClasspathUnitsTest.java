package ua.danyazero.obsession.processor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.codec.BlueprintCodec;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.TagKind;
import ua.danyazero.obsession.blueprint.LookupResult;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

public class ClasspathUnitsTest {

    private static final ComponentUnit BADGE = new ComponentUnit(new ComponentBlueprint(
            "lib.ui.Badge", "Badge", "Badge.java", false, null, null, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
            new ElementNode("p", TagKind.NORMAL, List.of(), List.of(), List.of(), null, List.of(), new Position(3, 5))));

    @TempDir
    Path library;

    @Test
    void blueprintOnTheClasspath_isFound() throws IOException {
        write("lib.ui.Badge", BlueprintCodec.encode(BADGE));

        var lookup = withClasspath(units -> units.find("lib.ui.Badge"));

        assertEquals(new LookupResult.Found(BADGE), lookup);
    }

    @Test
    void componentThatIsNotOnTheClasspath_isMissing() {
        assertEquals(new LookupResult.Missing(), withClasspath(units -> units.find("lib.ui.Badge")));
    }

    @Test
    void blueprintThatIsNotJson_isBroken() throws IOException {
        write("lib.ui.Badge", "{ not json".getBytes());

        var lookup = assertInstanceOf(LookupResult.Broken.class, withClasspath(units -> units.find("lib.ui.Badge")));

        assertFalse(lookup.reason().isBlank());
    }

    @Test
    void blueprintOfAnotherClass_isBroken() throws IOException {
        write("lib.ui.Other", BlueprintCodec.encode(BADGE));

        var lookup = assertInstanceOf(LookupResult.Broken.class, withClasspath(units -> units.find("lib.ui.Other")));

        assertEquals("the file describes lib.ui.Badge", lookup.reason());
    }

    @Test
    void file_isReadOnce() throws IOException {
        write("lib.ui.Badge", BlueprintCodec.encode(BADGE));

        var second = withClasspath(units -> {
            units.find("lib.ui.Badge");
            delete("lib.ui.Badge");

            return units.find("lib.ui.Badge");
        });

        assertEquals(new LookupResult.Found(BADGE), second);
    }

    private void write(String qualifiedName, byte[] bytes) throws IOException {
        var file = library.resolve(BlueprintCodec.path(qualifiedName));
        Files.createDirectories(file.getParent());
        Files.write(file, bytes);
    }

    private void delete(String qualifiedName) {
        try {
            Files.delete(library.resolve(BlueprintCodec.path(qualifiedName)));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private <T> T withClasspath(Function<ClasspathUnits, T> action) {
        var result = new AtomicReference<T>();
        var probe = new AbstractProcessor() {
            @Override
            public Set<String> getSupportedAnnotationTypes() {
                return Set.of("*");
            }

            @Override
            public SourceVersion getSupportedSourceVersion() {
                return SourceVersion.latestSupported();
            }

            @Override
            public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
                if (!round.processingOver() && result.get() == null) {
                    result.set(action.apply(new ClasspathUnits(processingEnv.getFiler())));
                }

                return false;
            }
        };

        Compilation.run(probe, List.of("-classpath", library.toString()), "class X { }");

        return result.get();
    }
}
