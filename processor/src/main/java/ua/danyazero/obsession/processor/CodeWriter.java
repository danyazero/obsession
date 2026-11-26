package ua.danyazero.obsession.processor;

import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.generator.*;
import ua.danyazero.obsession.generator.js.RuntimeManifest;
import ua.danyazero.obsession.generator.names.ClassName;
import ua.danyazero.obsession.linker.LinkResult;

import javax.annotation.processing.Filer;
import javax.annotation.processing.Messager;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import javax.tools.Diagnostic;
import javax.tools.StandardLocation;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class CodeWriter {

    static final String DIRECTORY = "META-INF/obsession/";
    static final String MANIFEST = DIRECTORY + "runtime.properties";

    private final Filer filer;
    private final Messager messager;
    private final Elements elements;
    private final RuntimeManifest manifest;
    private final Set<String> rendered = new HashSet<>();

    CodeWriter(Filer filer, Elements elements, Messager messager, RuntimeManifest manifest) {
        this.filer = filer;
        this.elements = elements;
        this.messager = messager;
        this.manifest = manifest;
    }

    void write(TypeElement page, LinkResult result, Set<String> compiled) {
        var closure = closureOf(result);
        var closureList = new ArrayList<>(closure.values());

        var renderers = new LinkedHashMap<String, ComponentOutput>();
        try {
            for (var component : closureList) {
                var name = component.blueprint().qualifiedName();
                if (compiled.contains(name) && !rendered.contains(name)) {
                    renderers.put(name, Generator.component(component));
                }
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            messager.printMessage(Diagnostic.Kind.WARNING, "The page " + page + " has no renderer: " + e.getMessage(), page);
            return;
        }

        for (var component : closureList) {
            var name = component.blueprint().qualifiedName();
            var renderer = ClassName.renderer(name).qualifiedName();
            if (!compiled.contains(name) && elements.getTypeElement(renderer) == null) {
                messager.printMessage(Diagnostic.Kind.WARNING, "The page " + page + " has no code: The component " + name + " of another module has no renderer " + renderer, page);
                return;
            }
        }

        var root = closure.get(result.root());
        if (root == null) {
            messager.printMessage(Diagnostic.Kind.WARNING, "The page " + page + " has no bundle: The closure of the page " + result.root() + " has no plan for it", page);
            return;
        }

        PageOutput output;
        try {
            output = Generator.page(new Page(closure.get(result.root()), manifest, closureList));
        } catch (IllegalArgumentException | IllegalStateException e) {
            messager.printMessage(Diagnostic.Kind.WARNING, "The page " + page + " has no bundle: " + e.getMessage(), page);
            return;
        }

        try {
            for (var entry : renderers.entrySet()) {
                var renderer = entry.getValue();
                source(renderer.name().qualifiedName(), renderer.source(), page);
                rendered.add(entry.getKey());
            }
            source(output.shell().qualifiedName(), output.source(), page);
            resource(DIRECTORY + output.bundleFile(), output.bundle(), page);
        } catch (IOException e) {
            messager.printMessage(Diagnostic.Kind.ERROR, "Cannot write the code of the page " + result.root() + ": " + e.getMessage(), page);
        }

    }

    static RuntimeManifest readRuntimeManifest() throws IOException {
        try (var in = CodeWriter.class.getClassLoader().getResourceAsStream(MANIFEST)) {
            if (in == null) {
                throw new FileNotFoundException("the file is not on the class path of the processor");
            }

            var properties = new Properties();
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));

            return RuntimeManifest.from(properties);
        }
    }

    private static Map<String, Component> closureOf(LinkResult linkResult) {
        var closure = new HashMap<String, Component>();
        for (var entry : linkResult.plans().entrySet()) {
            var name = entry.getKey();
            if (linkResult.unitOf(name) instanceof ComponentUnit unit) {
                closure.put(unit.qualifiedName(), new Component(linkResult.idOf(name), unit.blueprint(), entry.getValue()));
            }
        }

        return closure;
    }

    private void source(String className, String source, Element origin) throws IOException {
        var file = filer.createSourceFile(className, origins(origin));
        try (var out = file.openWriter()) {
            out.write(source);
        }
    }

    private void resource(String path, String text, Element origin) throws IOException {
        var file = filer.createResource(StandardLocation.CLASS_OUTPUT, "", path, origins(origin));
        try (var out = file.openOutputStream()) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static Element[] origins(Element origin) {
        return origin == null ? new Element[0] : new Element[]{origin};
    }

}