package ua.danyazero.obsession.analyzer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.danyazero.obsession.analyzer.lowering.JavacFixture;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.ElementFilter;
import javax.tools.ToolProvider;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ForeignConstructorTest {

    private static final String LIBRARY = """
            package lib;
            public class Badge {
                String label;
                int size;
                public Badge(String label) { this.label = label; }
                public Badge(String label, int size) { this.label = label; this.size = size; }
            }
            """;

    private static final ConstructorBinding LABEL = new ConstructorBinding(
            List.of("java.lang.String"),
            List.of(ParameterBinding.of(new Target.Prop("label"))));

    private static final ConstructorBinding LABEL_AND_SIZE = new ConstructorBinding(
            List.of("java.lang.String", "int"),
            List.of(ParameterBinding.of(new Target.Prop("label")), ParameterBinding.of(new Target.Prop("size"))));

    private static final ComponentBlueprint BADGE = new ComponentBlueprint(
            "lib.Badge", "Badge", "Badge.java", false, null, null, List.of(),
            List.of(new PropField("label", TypeRef.declared("java.lang", "String"), false, null), new PropField("size", new TypeRef.Primitive(PrimitiveKind.INT), false, null)),
            List.of(LABEL, LABEL_AND_SIZE), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Expression.ERROR);

    @TempDir
    Path directory;

    @Test
    void constructorOfAnotherModule_isTheBindingOfItsBlueprint() throws Exception {
        var fx = fixtureWithLibrary();
        var constructors = new Constructors(fx.javac, found(BADGE));

        assertEquals(Optional.of(LABEL), constructors.bindingOf(constructor(fx, 1)));
    }

    @Test
    void overload_isChosenBySignature() throws Exception {
        var fx = fixtureWithLibrary();
        var constructors = new Constructors(fx.javac, found(BADGE));

        assertEquals(Optional.of(LABEL_AND_SIZE), constructors.bindingOf(constructor(fx, 2)));
    }

    @Test
    void constructorOfAnotherModule_withoutItsBlueprint_hasNoBinding() throws Exception {
        var fx = fixtureWithLibrary();
        var constructors = new Constructors(fx.javac);

        assertEquals(Optional.empty(), constructors.bindingOf(constructor(fx, 1)));
        assertEquals(new LookupResult.Missing(), constructors.lookupOf(fx.elements.getTypeElement("lib.Badge")));
    }

    @Test
    void constructorTheBlueprintDoesNotKnow_hasNoBinding() throws Exception {
        var fx = fixtureWithLibrary();
        var onlyOne = new ComponentBlueprint("lib.Badge", "Badge", "Badge.java", false, null, null, List.of(), List.of(),
                List.of(LABEL), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Expression.ERROR);
        var constructors = new Constructors(fx.javac, found(onlyOne));

        assertEquals(Optional.empty(), constructors.bindingOf(constructor(fx, 2)));
    }

    @Test
    void constructorOfAnotherModule_withABrokenBlueprint_hasNoBinding_andSaysWhy() throws Exception {
        var fx = fixtureWithLibrary();
        var constructors = new Constructors(fx.javac, name -> new LookupResult.Broken("the file is not json"));

        assertEquals(Optional.empty(), constructors.bindingOf(constructor(fx, 1)));
        assertEquals(new LookupResult.Broken("the file is not json"),
                constructors.lookupOf(fx.elements.getTypeElement("lib.Badge")));
    }

    @Test
    void propsOfAnotherModule_areTheOnesOfItsBlueprint() throws Exception {
        var fx = fixtureWithLibrary();
        var constructors = new Constructors(fx.javac, found(BADGE));

        var props = constructors.propsOf(fx.elements.getTypeElement("lib.Badge"));

        assertEquals(List.of("label", "size"), List.copyOf(props.keySet()));
        assertEquals(new PropField("size", new TypeRef.Primitive(PrimitiveKind.INT), false, null), props.get("size"));
    }

    @Test
    void propsOfAnotherModule_withoutItsBlueprint_areEmpty() throws Exception {
        var fx = fixtureWithLibrary();

        assertTrue(new Constructors(fx.javac).propsOf(fx.elements.getTypeElement("lib.Badge")).isEmpty());
    }

    @Test
    void headComponentOfAnotherModule_isReadFromItsHeadUnit() throws Exception {
        var fx = fixtureWithLibrary();
        var head = new HeadBlueprint("lib.Badge", "Badge", "Badge.java", BADGE.props(), BADGE.constructors(), Expression.ERROR);
        var constructors = new Constructors(fx.javac, name -> new LookupResult.Found(new HeadUnit(head)));

        assertEquals(Optional.of(LABEL_AND_SIZE), constructors.bindingOf(constructor(fx, 2)));
        assertEquals(List.of("label", "size"), List.copyOf(constructors.propsOf(fx.elements.getTypeElement("lib.Badge")).keySet()));
    }

    @Test
    void classWithSource_neverAsksTheLookup() throws Exception {
        var fx = JavacFixture.compile("class T { String label; T(String label) { this.label = label; } }");
        var constructors = new Constructors(fx.javac, name -> {
            throw new AssertionError("asked for " + name);
        });

        assertEquals(List.of(LABEL), constructors.of(fx.elements.getTypeElement("T")));
    }

    private static UnitLookup found(ComponentBlueprint blueprint) {
        return name -> new LookupResult.Found(new ComponentUnit(blueprint));
    }

    private JavacFixture fixtureWithLibrary() throws Exception {
        var source = Files.createDirectories(directory.resolve("src/lib")).resolve("Badge.java");
        Files.writeString(source, LIBRARY);
        var classes = Files.createDirectories(directory.resolve("classes"));

        var compiler = ToolProvider.getSystemJavaCompiler();
        assertEquals(0, compiler.run(null, null, null, "-d", classes.toString(), source.toString()));

        return JavacFixture.compile("class T { }", List.of("-classpath", classes.toString()));
    }

    private static ExecutableElement constructor(JavacFixture fx, int parameters) {
        TypeElement badge = fx.elements.getTypeElement("lib.Badge");

        return ElementFilter.constructorsIn(badge.getEnclosedElements()).stream()
                .filter(it -> it.getParameters().size() == parameters)
                .findFirst().orElseThrow();
    }
}
