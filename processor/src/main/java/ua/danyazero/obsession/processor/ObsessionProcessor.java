package ua.danyazero.obsession.processor;

import com.google.auto.service.AutoService;
import ua.danyazero.obsession.analyzer.Analyzer;
import ua.danyazero.obsession.api.Page;
import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.PageConfig;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.codec.BlueprintCodec;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.diagnostics.Problem;
import ua.danyazero.obsession.linker.LinkResult;
import ua.danyazero.obsession.linker.Linker;
import ua.danyazero.obsession.blueprint.LookupResult;
import ua.danyazero.obsession.linker.Units;

import java.io.IOException;
import java.util.*;

import javax.annotation.processing.*;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.ElementFilter;
import javax.tools.Diagnostic;

@AutoService(Processor.class)
@SupportedAnnotationTypes("*")
@SupportedOptions({ ObsessionProcessor.EMIT, ObsessionProcessor.DUMP })
public final class ObsessionProcessor extends AbstractProcessor {

    static final String EMIT = "obsession.emit";
    static final String DUMP = "obsession.dump";

    private Analyzer analyzer;
    private CodeWriter codeWriter;
    private BlueprintWriter writer;
    private ClasspathUnits classpath;
    private boolean emit;
    private boolean dump;

    private final Map<String, Unit> units = new TreeMap<>();
    private final Set<String> poisoned = new TreeSet<>();
    private final Set<Problem> reported = new HashSet<>();
    private final Map<String, LinkResult> links = new TreeMap<>();
    private final Map<String, TypeElement> paths = new HashMap<>();

    @Override
    public synchronized void init(ProcessingEnvironment env) {
        super.init(env);
        this.classpath = new ClasspathUnits(env.getFiler());
        this.analyzer = new Analyzer(env, classpath);
        this.writer = new BlueprintWriter(env.getFiler(), env.getElementUtils());
        this.emit = Boolean.parseBoolean(env.getOptions().get(EMIT));
        this.dump = Boolean.parseBoolean(env.getOptions().get(DUMP));

        try {
            this.codeWriter = new CodeWriter(env.getFiler(), env.getElementUtils(), env.getMessager(), CodeWriter.readRuntimeManifest());
        } catch (IOException e) {
            env.getMessager().printMessage(Diagnostic.Kind.ERROR, "Cannot read the manifest manifest " + CodeWriter.MANIFEST + ", so no page gets its code: " + e.getMessage());
        }
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        if (roundEnv.processingOver()) {
            if (codeWriter != null) {
                codeWriter.index();
            }
            return false;
        }

        var pages = new ArrayList<TypeElement>();
        var boundaries = new ArrayList<TypeElement>();
        for (var type : typesIn(roundEnv.getRootElements())) {
            analyzer.checkJavaScript(type);
            if (!(analyzer.isComponent(type) && lower(type))) continue;

            if (isPage(type)) {
                checkPath(type);
                pages.add(type);
            } else if (Units.isBoundary(units.get(type.getQualifiedName().toString()))) {
                boundaries.add(type);
            }
        }

        for (var boundary : boundaries) {
            var result = link(boundary);
            if (codeWriter != null && !result.hasErrors()) {
                codeWriter.renderer(boundary, result);
            }
        }

        for (var page : pages) {
            var result = link(page);
            if (codeWriter != null && !result.hasErrors()) {
                codeWriter.page(page, result);
            }
        }

        return false;
    }

    private static List<TypeElement> typesIn(Collection<? extends Element> elements) {
        var types = new ArrayList<TypeElement>();
        for (var type : ElementFilter.typesIn(List.copyOf(elements))) {
            types.add(type);
            types.addAll(typesIn(type.getEnclosedElements()));
        }

        return types;
    }

    private void checkPath(TypeElement page) {
       if (!(units.get(page.getQualifiedName().toString()) instanceof ComponentUnit(var blueprint))) return;

       var path = blueprint.page().path();
       var first = paths.putIfAbsent(PageConfig.route(path), page);
       if (first == null) return;

       var message = ErrorCode.PAGE_PATH_DUPLICATE.format(
               first.getQualifiedName(),
               page.getQualifiedName(),
               path
       );
       processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, message, first);
       processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, message, page);
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    Map<String, Unit> getUnits() {
        return units;
    }

    Set<String> getPoisoned() {
        return poisoned;
    }

    Map<String, LinkResult> getLinks() {
        return links;
    }

    private boolean lower(TypeElement type) {
        var name = type.getQualifiedName().toString();
        var lowered = analyzer.analyze(type);

        if (lowered.isEmpty()) {
            poisoned.add(name);
            return false;
        }

        var unit = lowered.get().unit();
        units.put(name, unit);
        if (dump) note(BlueprintCodec.dump(unit));
        if (emit) write(type, unit);
        if (codeWriter != null && !lowered.get().actions().isEmpty()) {
            codeWriter.actions(type, lowered.get().actions());
        }

        return true;
    }

    private LinkResult link(TypeElement component) {
        return link(component.getQualifiedName().toString(), component);
    }

    private LinkResult link(String name, TypeElement component) {
        var result = Linker.link(name, this::lookup);

        links.put(name, result);
        result.problems().stream()
                .filter(problem -> !isAboutPoisoned(problem))
                .filter(reported::add)
                .forEach(problem -> report(problem, component));

        return result;
    }

    private void report(Problem problem, TypeElement page) {
        var message = new StringBuilder(problem.message());
        for (var frame : problem.trail()) {
            message.append("\n  at ").append(frame.unit())
                    .append(" (").append(frame.sourceFile())
                    .append(":").append(frame.position()).append(')');
        }

        processingEnv.getMessager().printMessage(kindOf(problem), message, page);
    }

    private static Diagnostic.Kind kindOf(Problem problem) {
        return switch (problem.severity()) {
            case ERROR -> Diagnostic.Kind.ERROR;
            case WARNING -> Diagnostic.Kind.WARNING;
            case NOTE ->  Diagnostic.Kind.NOTE;
        };
    }

    private LookupResult lookup(String name) {
        var unit = units.get(name);
        if (unit != null) return new LookupResult.Found(unit);
        if (poisoned.contains(name)) return new LookupResult.Missing();

        return classpath.find(name);
    }

    private void write(TypeElement type, Unit unit) {
        try {
            writer.write(type, unit);
        } catch (IOException | RuntimeException e) {
            processingEnv.getMessager().printMessage(
                    Diagnostic.Kind.ERROR,
                    "Cannot write the blueprint of " + unit.qualifiedName() + ": " + e.getMessage(),
                    type
            );
        }
    }

    private void note(String message) {
        processingEnv.getMessager().printMessage(
                Diagnostic.Kind.NOTE,
                message
        );
    }

    private boolean isAboutPoisoned(Problem problem) {
        return problem.code() == ErrorCode.LINK_UNIT_MISSING && poisoned.contains(problem.args().getFirst());
    }

    private static boolean isPage(TypeElement type) {
        return type.getAnnotation(Page.class) != null;
    }

}