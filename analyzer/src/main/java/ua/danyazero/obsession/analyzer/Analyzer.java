package ua.danyazero.obsession.analyzer;

import java.util.Optional;

import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;

import com.sun.source.util.Trees;

import ua.danyazero.obsession.analyzer.diagnostics.JavacDiagnostics;
import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.UnitLookup;

public final class Analyzer {

	private final Lowerings lowerings;
	private final JavacDiagnostics diagnostics;

	public Analyzer(ProcessingEnvironment env, UnitLookup lookup) {
    	var trees = Trees.instance(env);
    	var javac = new Javac(trees, env.getTypeUtils(), env.getElementUtils());
    
    	this.diagnostics = new JavacDiagnostics(trees);
    	this.lowerings = new Lowerings(javac, lookup, diagnostics);
	}

	public boolean isComponent(Element element) {
	    return element instanceof TypeElement type && lowerings.components().isComponent(type);
	}

	public Optional<Unit> analyze(TypeElement type) {
	    var before = diagnostics.errorCount();
		var blueprint = lowerings.components().lower(type);
		if (diagnostics.errorCount() > before) return Optional.empty();

		return Optional.of(new ComponentUnit(blueprint));
	}
}