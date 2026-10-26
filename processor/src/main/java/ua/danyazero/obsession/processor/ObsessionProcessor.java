package ua.danyazero.obsession.processor;

import com.google.auto.service.AutoService;
import ua.danyazero.obsession.analyzer.Analyzer;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.codec.BlueprintCodec;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import javax.annotation.processing.*;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;

@AutoService(Processor.class)
@SupportedAnnotationTypes("*")
@SupportedOptions({ ObsessionProcessor.EMIT, ObsessionProcessor.DUMP })
public final class ObsessionProcessor extends AbstractProcessor {

    static final String EMIT = "obsession.emit";
    static final String DUMP = "obsession.dump";

    private Analyzer analyzer;
    private BlueprintWriter writer;
    private boolean emit;
    private boolean dump;

    private final Map<String, Unit> units = new TreeMap<>();
    private final Set<String> poisoned = new TreeSet<>();

    @Override
    public synchronized void init(ProcessingEnvironment env) {
        super.init(env);
        this.analyzer = new Analyzer(env);
        this.writer = new BlueprintWriter(env.getFiler(), env.getElementUtils());
        this.emit = Boolean.parseBoolean(env.getOptions().get(EMIT));
        this.dump = Boolean.parseBoolean(env.getOptions().get(DUMP));
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        if (roundEnv.processingOver()) return false;

        for (var element : roundEnv.getRootElements()) {
            if (element instanceof TypeElement type && analyzer.isComponent(type)) lower(type);
        }

        return false;
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    private void lower(TypeElement type) {
        var name = type.getQualifiedName().toString();
        var unit = analyzer.analyze(type);

        if (unit.isEmpty()) {
            poisoned.add(name);
            return;
        }

        units.put(name, unit.get());
        if (dump) note(BlueprintCodec.dump(unit.get()));
        if (emit) write(type, unit.get());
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

    Map<String, Unit> getUnits() {
        return units;
    }

    Set<String> getPoisoned() {
        return poisoned;
    }

}