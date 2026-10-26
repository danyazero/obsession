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
public final class ObsessionProcessor extends AbstractProcessor {

    private Analyzer analyzer;
    private final Map<String, Unit> units = new TreeMap<>();
    private final Set<String> poisoned = new TreeSet<>();

    @Override
    public synchronized void init(ProcessingEnvironment env) {
        super.init(env);
        this.analyzer = new Analyzer(env);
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
        analyzer.analyze(type).ifPresentOrElse(
                it -> units.put(name, it),
                () -> poisoned.add(name)
        );
    }

    Map<String, Unit> getUnits() {
        return units;
    }

    Set<String> getPoisoned() {
        return poisoned;
    }

}