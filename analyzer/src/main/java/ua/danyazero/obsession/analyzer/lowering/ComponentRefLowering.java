package ua.danyazero.obsession.analyzer.lowering;

import java.util.ArrayList;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;

import com.sun.source.tree.NewClassTree;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.analyzer.ParameterBinding.Target;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.api.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.Expression;

public class ComponentRefLowering {

	private final Javac javac;
	private final ValueLowering values;
	private final Constructors constructors;
	private final Diagnostics diagnostics;

	public ComponentRefLowering(
	    Javac javac,
		ValueLowering values,
		Constructors constructors,
		Diagnostics diagnostics
	) {
	    this.javac = javac;
		this.values = values;
		this.constructors = constructors;
		this.diagnostics = diagnostics;
	}

	Expression lower(NewClassTree tree, Scope scope) {
	    var at = scope.at(tree);
		if (tree.getClassBody() != null
            || !(javac.elementOf(at) instanceof ExecutableElement constructor) 
            || constructor.isVarArgs()
		    || !(constructor.getEnclosingElement() instanceof TypeElement type)
			|| !javac.isComponent(type.asType())) {
                
			return diagnostics.error(at.path(), ErrorCode.VIEW_COMPONENT_UNSUPPORTED, tree);
		}

		var bindings = constructors.bindingOf(constructor).parameters();
		var props = new ArrayList<FieldValue>();
		var seeds = new ArrayList<FieldValue>();

		for (int i = 0; i < tree.getArguments().size(); i++) {
		    var targets = bindings.get(i).targets();
			if (targets.isEmpty()) continue;
			
			var value = values.lower(tree.getArguments().get(i), at);
			if (value.isError()) return Expression.ERROR;

			for (var target : targets) {
			    (target instanceof Target.Prop ? props : seeds).add(new FieldValue(target.field(), value));
			}
		}

		return new ComponentReference(
		    type.getQualifiedName().toString(),
			props,
			seeds,
			javac.positionOf(at.path())
		);
	}

}