package ua.danyazero.obsession.processor;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.Hash;
import ua.danyazero.obsession.blueprint.action.Action;
import ua.danyazero.obsession.generator.*;
import ua.danyazero.obsession.generator.js.RuntimeManifest;
import ua.danyazero.obsession.generator.names.ClassName;
import ua.danyazero.obsession.linker.LinkResult;
import ua.danyazero.obsession.runtime.ActionIndex;
import ua.danyazero.obsession.runtime.PageEntry;
import ua.danyazero.obsession.runtime.PageIndex;

import javax.annotation.processing.Filer;
import javax.annotation.processing.Messager;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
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
    private final List<PageEntry> index = new ArrayList<>();
    private final List<ActionIndex.Entry> actionIndex = new ArrayList<>();

    CodeWriter(Filer filer, Elements elements, Messager messager, RuntimeManifest manifest) {
        this.filer = filer;
        this.elements = elements;
        this.messager = messager;
        this.manifest = manifest;
    }

    void page(TypeElement page, LinkResult result) {
        var closure = closureOf(result);
        var root = closure.get(result.root());
        if (root == null) {
            messager.printMessage(Diagnostic.Kind.WARNING, "The page " + page + " has no bundle: The closure of the page " + result.root() + " has no plan for it", page);
            return;
        }

        for (var name : closure.keySet()) {
            if (!name.equals(result.root()) && !hasRenderer(name)) {
                messager.printMessage(Diagnostic.Kind.WARNING, "The page " + page + " has no code: The component " + name + " has no renderer " + ClassName.renderer(name).qualifiedName(), page);
                return;
            }
        }

        ComponentOutput renderer;
        try {
            renderer = Generator.component(root, FieldAccess.DIRECT);
        } catch (IllegalArgumentException | IllegalStateException e) {
            messager.printMessage(Diagnostic.Kind.ERROR, "The page " + page + " has no renderer: " + e.getMessage(), page);
            return;
        }

        PageOutput output;
        try {
            output = Generator.page(new Page(result.head(), root, manifest, List.copyOf(closure.values()), blueprintsOf(result)));
        } catch (GeneratorException e) {
            messager.printMessage(Diagnostic.Kind.ERROR, e.getMessage(), page);
            return;
        } catch (IllegalArgumentException | IllegalStateException e) {
            messager.printMessage(Diagnostic.Kind.ERROR, "The page " + page + " has no bundle: " + e.getMessage(), page);
            return;
        }

        try {
            source(renderer.name().qualifiedName(), renderer.source(), page);
            rendered.add(result.root());
            source(output.shell().qualifiedName(), output.source(), page);
            resource(DIRECTORY + output.bundle().file(), output.bundle().content(), page);
            if (output.hasStylesheet()) {
                resource(DIRECTORY + output.stylesheet().file(), output.stylesheet().content(), page);
            }
            index.add(new PageEntry(
                    root.blueprint().page().path(),
                    root.blueprint().qualifiedName(),
                    output.shell().qualifiedName(),
                    output.bundle().file(),
                    manifest.file(),
                    output.modules(),
                    output.hasStylesheet() ? output.stylesheet().file() : null
            ));
        } catch (IOException e) {
            messager.printMessage(Diagnostic.Kind.ERROR, "Cannot write the code of the page " + result.root() + ": " + e.getMessage(), page);
        }
    }

    void actions(TypeElement component, List<Action> actions) {
        var name = component.getQualifiedName().toString();
        try {
            var output = Generator.actions(name, actions);
            source(output.name().qualifiedName(), output.source(), component);
            actionIndex.add(new ActionIndex.Entry(Hash.id(name), output.name().qualifiedName()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            messager.printMessage(Diagnostic.Kind.ERROR, "The component " + component + " has no actions class: " + e.getMessage(), component);
        } catch (IOException e) {
            messager.printMessage(Diagnostic.Kind.ERROR, "Cannot write the actions class of " + name + ": " + e.getMessage(), component);
        }
    }

    void index() {
        if (!index.isEmpty()) {
            try {
                resource(PageIndex.FILE, PageIndex.write(index), null);
            } catch (IOException e) {
                messager.printMessage(Diagnostic.Kind.ERROR, "Cannot write the page index " + PageIndex.FILE + ": " + e.getMessage());
            }
        }
        if (!actionIndex.isEmpty()) {
            try {
                resource(ActionIndex.FILE, ActionIndex.write(actionIndex), null);
            } catch (IOException e) {
                messager.printMessage(Diagnostic.Kind.ERROR, "Cannot write the action index " + ActionIndex.FILE + ": " + e.getMessage());
            }
        }
    }

    void renderer(TypeElement component, LinkResult result) {
        var root = closureOf(result).get(result.root());
        if (root == null) {
            messager.printMessage(Diagnostic.Kind.WARNING, "The component " + component + " has no renderer: The closure of " + result.root() + " has no plan for it", component);
            return;
        }

        ComponentOutput renderer;
        try {
            renderer = Generator.component(root, fieldAccessOf(component));
        } catch (IllegalArgumentException | IllegalStateException e) {
            messager.printMessage(Diagnostic.Kind.ERROR, "The component " + component + " has no renderer: " + e.getMessage(), component);
            return;
        }

        try {
            source(renderer.name().qualifiedName(), renderer.source(), component);
            rendered.add(result.root());
        } catch (IOException e) {
            messager.printMessage(Diagnostic.Kind.ERROR, "Cannot write the renderer of " + result.root() + ": " + e.getMessage(), component);
        }
    }

    private static FieldAccess fieldAccessOf(TypeElement component) {
        return component.getKind() == ElementKind.RECORD ? FieldAccess.ACCESSOR : FieldAccess.DIRECT;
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

    private List<ComponentBlueprint> blueprintsOf(LinkResult linkResult) {
        var blueprints = new ArrayList<ComponentBlueprint>();
        for (var unit : linkResult.units().values()) {
            if (unit instanceof ComponentUnit(var blueprint)) {
                blueprints.add(blueprint);
            }
        }

        return blueprints;
    }

    private static Map<String, Component> closureOf(LinkResult linkResult) {
        var closure = new LinkedHashMap<String, Component>();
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

    private boolean hasRenderer(String component) {
        return rendered.contains(component)
               || elements.getTypeElement(ClassName.renderer(component).qualifiedName()) != null;
    }

}