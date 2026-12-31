package ua.danyazero.obsession.analyzer;

import java.util.Optional;

import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;

import com.sun.source.util.Trees;

import ua.danyazero.obsession.analyzer.diagnostics.JavacDiagnostics;
import ua.danyazero.obsession.analyzer.lowering.JsModuleChecks;
import ua.danyazero.obsession.analyzer.lowering.LoweredUnit;
import ua.danyazero.obsession.blueprint.UnitLookup;

public final class Analyzer {

	private final Lowerings lowerings;
	private final JsModuleChecks modules;
	private final JavacDiagnostics diagnostics;

	public Analyzer(ProcessingEnvironment env, UnitLookup lookup) {
    	var trees = Trees.instance(env);
    	var javac = new Javac(trees, env.getTypeUtils(), env.getElementUtils());
    
    	this.diagnostics = new JavacDiagnostics(trees);
    	this.lowerings = new Lowerings(javac, lookup, diagnostics);
    	this.modules = new JsModuleChecks(javac, diagnostics);
	}

	public boolean isComponent(Element element) {
	    return element instanceof TypeElement type
	           && (lowerings.components().isComponent(type) || lowerings.components().isHeadComponent(type));
	}

	public void checkJavaScript(TypeElement type) {
	    modules.report(type);
	}

	public Optional<LoweredUnit> analyze(TypeElement type) {
	    var before = diagnostics.errorCount();
		var lowered = lowerings.components().lower(type);
		if (diagnostics.errorCount() > before) return Optional.empty();

		return Optional.of(lowered);
	}
}