package ua.danyazero.obsession.analyzer.lowering;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.NewClassTree;

import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.Argument;
import ua.danyazero.obsession.blueprint.LookupResult;
import ua.danyazero.obsession.blueprint.Target;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.ItemPlace;
import ua.danyazero.obsession.blueprint.expression.SlotExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

public class ComponentRefLowering {

	private final Javac javac;
	private final ViewLowering views;
	private final ValueLowering values;
	private final Constructors constructors;
	private final HandlerLowering handlers;
	private final ComponentArguments mismatches;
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
		this.mismatches = new ComponentArguments(javac, diagnostics);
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
		var bound = boundFieldOf(binding.get().parameters().getFirst().targets());
		if (bound.isPresent()) {
			return diagnostics.error(scope.path(), ErrorCode.VIEW_BOUND_ARGUMENT_UNSUPPORTED,
					"The Ref of a row", bound.get(), type.getQualifiedName().toString());
		}

		var argument = new Argument(
				javac.erasedRefOf(constructor.getParameters().getFirst().asType()),
				javac.typeRefOf(constructor.getParameters().getFirst().asType()),
				item,
				binding.get().parameters().getFirst().targets()
		);

        return new ComponentReference(
				type.getQualifiedName().toString(),
				List.of(argument),
				javac.positionOf(scope.path())
		);
    }

    Expression lower(NewClassTree tree, Scope scope) {
	    var at = scope.at(tree);
		var unmatched = unmatchedComponent(tree, at);
		if (unmatched.isPresent()) return mismatches.report(tree, unmatched.get(), at);

		if (tree.getClassBody() != null
            || !(javac.elementOf(at) instanceof ExecutableElement constructor) 
            || constructor.isVarArgs()
		    || !(constructor.getEnclosingElement() instanceof TypeElement type)
			|| !(javac.isComponent(type.asType()) || javac.isHeadComponent(type.asType()))) {
                
			return diagnostics.error(at.path(), ErrorCode.VIEW_COMPONENT_UNSUPPORTED, tree);
		}

		var binding = constructors.bindingOf(constructor);
		if (binding.isEmpty()) return unavailable(type, at);
		var bindings = binding.get().parameters();
		var arguments = new ArrayList<Argument>();

		for (int i = 0; i < tree.getArguments().size(); i++) {
		    var targets = bindings.get(i).targets();

			var argument = tree.getArguments().get(i);

			var parameterType = constructor.getParameters().get(i).asType();

			var bound = boundFieldOf(targets);
			final Expression value;
			if (bound.isPresent()) {
				value = place(argument, type, bound.get(), at);
			} else if (javac.isElement(parameterType)) {
				value = views.lower(argument, at);
				if (forwardsSlot(value)) {
					return diagnostics.error(at.at(argument).path(), ErrorCode.VIEW_SLOT_FORWARDED, slotNameIn(value));
				}
			} else if (javac.isRef(parameterType)) {
				value = values.lowerRef(argument, at);
			} else if (isCallback(type, targets)) {
				value = handlers.lower(argument, parameterType, at);
			} else {
				value = values.lowerAssigned(argument, parameterType, at);
			}
			if (value.isError()) return Expression.ERROR;
			if (isListProp(parameterType, targets) && !ListLowering.hasOwner(value)) {
				return diagnostics.error(at.at(argument).path(), ErrorCode.VALUE_LIST_WITHOUT_OWNER, argument);
			}

			arguments.add(new Argument(javac.erasedRefOf(parameterType), javac.typeRefOf(javac.typeOf(at.at(argument))), value, targets));
		}

		return new ComponentReference(
		    type.getQualifiedName().toString(),
			arguments,
			javac.positionOf(at.path())
		);
	}

	private Optional<TypeElement> unmatchedComponent(NewClassTree tree, Scope at) {
		if (tree.getClassBody() != null || javac.elementOf(at) instanceof ExecutableElement) return Optional.empty();

		return javac.typeOf(at.advance(tree.getIdentifier()))
				.filter(it -> it.asType().getKind() != TypeKind.ERROR)
				.filter(it -> javac.isComponent(it.asType()) || javac.isHeadComponent(it.asType()));
	}

	private Expression place(ExpressionTree argument, TypeElement type, String field, Scope scope) {
		var argumentScope = scope.at(argument);
		var place = values.lowerPlace(argument, scope);
		if (place.isEmpty()) {
			return diagnostics.error(argumentScope.path(), ErrorCode.VIEW_BOUND_ARGUMENT_UNSUPPORTED,
					argument, field, type.getQualifiedName().toString());
		}
		if (place.get().isError()) return Expression.ERROR;
		if (place.get() instanceof ItemPlace && !scope.owner().isReactive()) {
			return diagnostics.error(argumentScope.path(), ErrorCode.VALUE_REF_ACTION_STATIC,
					argument, scope.owner().getQualifiedName());
		}

		var placeType = javac.typeOf(argumentScope);
		for (var declared : ElementFilter.fieldsIn(type.getEnclosedElements())) {
			if (!declared.getSimpleName().contentEquals(field)) continue;

			var fieldType = javac.memberTypeOf(javac.typeOf(scope), declared);
			if (!javac.isSameType(placeType, fieldType)) {
				return diagnostics.error(argumentScope.path(), ErrorCode.VIEW_BOUND_TYPE_MISMATCH,
						nameOf(place.get(), argument), javac.printedName(placeType), field, javac.printedName(fieldType));
			}
		}

		return place.get();
	}

	private static String nameOf(Expression place, ExpressionTree argument) {
		return place instanceof VariableExpression variable ? variable.name() : argument.toString();
	}

	private static Optional<String> boundFieldOf(List<Target> targets) {
		return targets.stream()
				.filter(it -> it instanceof Target.Bound)
				.map(Target::field)
				.findFirst();
	}

	private static String slotNameIn(Expression value) {
		return switch (value) {
			case SlotExpression slot -> slot.name();
			case ConditionExpression condition -> forwardsSlot(condition.left()) ? slotNameIn(condition.left()) : slotNameIn(condition.right());
			default -> throw new IllegalArgumentException("Not a forwarded slot: " + value);
		};
	}

	private boolean isListProp(TypeMirror type, List<Target> targets) {
		return javac.isReactiveList(type) && targets.stream().anyMatch(it -> it instanceof Target.Prop);
	}

	private static boolean forwardsSlot(Expression value) {
		return switch (value) {
			case SlotExpression ignored -> true;
			case ConditionExpression condition -> forwardsSlot(condition.left()) || forwardsSlot(condition.right());
			default -> false;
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