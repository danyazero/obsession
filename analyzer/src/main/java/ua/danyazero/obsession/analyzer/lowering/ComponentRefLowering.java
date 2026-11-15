package ua.danyazero.obsession.analyzer.lowering;

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.NewClassTree;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.LookupResult;
import ua.danyazero.obsession.blueprint.Target;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.SlotExpression;

public class ComponentRefLowering {

	private final Javac javac;
	private final ViewLowering views;
	private final ValueLowering values;
	private final Constructors constructors;
	private final HandlerLowering handlers;
	private final Diagnostics diagnostics;


	public ComponentRefLowering(
	    Javac javac,
		ViewLowering views,
		ValueLowering values,
		HandlerLowering handlers,
		Constructors constructors,
		Diagnostics diagnostics
	) {
	    this.javac = javac;
		this.views = views;
		this.values = values;
		this.constructors = constructors;
		this.handlers = handlers;
		this.diagnostics = diagnostics;
	}

    public Expression lowerRow(MemberReferenceTree factory, Expression item, Scope scope) {
		if (
				factory.getMode() != MemberReferenceTree.ReferenceMode.NEW
				|| !(javac.elementOf(scope) instanceof ExecutableElement constructor)
				|| constructor.isVarArgs()
				|| constructor.getParameters().size() != 1
				|| !javac.isRef(constructor.getParameters().getFirst().asType())
				|| !(constructor.getEnclosingElement() instanceof TypeElement type)
				|| !javac.isComponent(type.asType())
		) {
			return diagnostics.error(scope.path(), ErrorCode.VIEW_EACH_FACTORY_UNSUPPORTED);
		}

		var binding = constructors.bindingOf(constructor);
		if (binding.isEmpty()) return unavailable(type, scope);

		var props = new ArrayList<FieldValue>();
		var seeds = new ArrayList<FieldValue>();
		for (var target : binding.get().parameters().getFirst().targets()) {
			if (target instanceof Target.Prop) {
				props.add(new FieldValue(target.field(), item));
			} else {
				seeds.add(new FieldValue(target.field(), item));
			}
		}

        return new ComponentReference(
				type.getQualifiedName().toString(),
				props,
				seeds,
				javac.positionOf(scope.path())
		);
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

		var binding = constructors.bindingOf(constructor);
		if (binding.isEmpty()) return unavailable(type, at);
		var bindings = binding.get().parameters();
		var props = new ArrayList<FieldValue>();
		var seeds = new ArrayList<FieldValue>();

		for (int i = 0; i < tree.getArguments().size(); i++) {
		    var targets = bindings.get(i).targets();
			if (targets.isEmpty()) continue;
			
			var argument = tree.getArguments().get(i);

			var parameterType = constructor.getParameters().get(i).asType();

			final Expression value;
			if (javac.isElement(parameterType)) {
				value = views.lower(argument, at);
				if (forwardsSlot(value)) {
					return diagnostics.error(at.at(argument).path(), ErrorCode.VIEW_SLOT_FORWARDED, slotNameIn(value));
				}
			} else if (javac.isRef(parameterType)) {
				value = values.lowerRef(argument, at);
			} else if (isCallback(type, targets)) {
				value = handlers.lower(argument, parameterType, at);
			} else {
				value = values.lower(argument, at);
			}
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

    private static boolean forwardsSlot(Expression value) {
        return switch (value) {
			case SlotExpression ignored -> true;
			case ConditionExpression condition -> forwardsSlot(condition.left()) || forwardsSlot(condition.right());
            default -> false;
		};
    }

	private static String slotNameIn(Expression value) {
		return switch (value) {
			case SlotExpression slot -> slot.name();
			case ConditionExpression condition -> forwardsSlot(condition.left()) ? slotNameIn(condition.left()) : slotNameIn(condition.right());
			default -> throw new IllegalArgumentException("Not a forwarded slot: " + value);
		};
	}

    private boolean isCallback(TypeElement type, List<Target> targets) {
	    for (var target : targets) {
			if (target instanceof Target.Prop) {
			    var prop = constructors.propOf(type, target.field());
				if (prop.isPresent()) return prop.get().isCallback();
			}
		}

	    return false;
	}

	private Expression unavailable(TypeElement type, Scope at) {
		var name = type.getQualifiedName();
		return switch (constructors.lookupOf(type)) {
			case LookupResult.Missing ignored -> diagnostics.error(at.path(), ErrorCode.VIEW_COMPONENT_BLUEPRINT_MISSING, name);
			case LookupResult.Broken broken -> diagnostics.error(at.path(), ErrorCode.VIEW_COMPONENT_BLUEPRINT_BROKEN, name, broken.reason());
			case LookupResult.Found ignored -> diagnostics.error(at.path(), ErrorCode.VIEW_COMPONENT_BLUEPRINT_BROKEN, name,
					"it does not describe the constructor that is called");
		};
	}

}