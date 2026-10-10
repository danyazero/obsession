package ua.danyazero.obsession.analyzer;

import com.google.auto.service.AutoService;
import com.sun.source.util.Trees;
import ua.danyazero.obsession.analyzer.diagnostics.JavacDiagnostics;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.expression.ComponentBlueprint;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.Processor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;
import java.util.Set;

@AutoService(Processor.class)
@SupportedAnnotationTypes("*")
public final class AnalyzerProcessor extends AbstractProcessor {

    private Lowerings lowerings;
    private Diagnostics diagnostics;

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public synchronized void init(ProcessingEnvironment environment) {
        super.init(environment);

        var trees = Trees.instance(environment);
        var javac = new Javac(trees, environment.getTypeUtils(), environment.getElementUtils());

        this.diagnostics = new JavacDiagnostics(trees);
        this.lowerings = new Lowerings(javac, diagnostics);
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
        if (round.processingOver()) return false;

        for (Element element : round.getRootElements()) {
            if (element instanceof TypeElement type 
                && lowerings.components().isComponent(type)) lower(type);
        }

        return false;
    }

    private void lower(TypeElement type) {
        var blueprint = lowerings.components().lower(type);
        if (diagnostics.hasErrors()) return;

        note(blueprint);
    }

    private void note(ComponentBlueprint blueprint) {
        processingEnv.getMessager()
                .printMessage(Diagnostic.Kind.NOTE, "obsession: " + blueprint);
    }

}
