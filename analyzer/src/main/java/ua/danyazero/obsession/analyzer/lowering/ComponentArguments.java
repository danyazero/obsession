package ua.danyazero.obsession.analyzer.lowering;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;

import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.NewClassTree;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.action.Handler;
import ua.danyazero.obsession.api.action.ServerSide;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;

class ComponentArguments {

    private final Javac javac;
    private final Diagnostics diagnostics;

    ComponentArguments(Javac javac, Diagnostics diagnostics) {
        this.javac = javac;
        this.diagnostics = diagnostics;
    }

    Expression report(NewClassTree tree, TypeElement type, Scope scope) {
        var constructors = ElementFilter.constructorsIn(type.getEnclosedElements());
        for (var constructor : constructors) {
            if (constructor.getParameters().size() != tree.getArguments().size()) continue;

            for (int i = 0; i < tree.getArguments().size(); i++) {
                var argument = tree.getArguments().get(i);
                var parameter = constructor.getParameters().get(i);

                var server = serverParameterOf(argument, scope);
                if (server.isPresent() && isBrowserSide(parameter.asType())) {
                    return diagnostics.error(scope.advance(argument), ErrorCode.VIEW_COMPONENT_ARGUMENT_SERVER,
                            argument, parameter.getSimpleName(), type.getQualifiedName(),
                            javac.printedName(parameter.asType()), javac.printedName(javac.boxed(server.get())));
                }
            }
        }

        return diagnostics.error(scope.path(), ErrorCode.VIEW_COMPONENT_CONSTRUCTOR,
                tree, type.getQualifiedName(), printed(type, constructors));
    }

    private Optional<TypeMirror> serverParameterOf(ExpressionTree argument, Scope scope) {
        return parametersOf(argument, scope).stream()
                .map(Element::asType)
                .filter(it -> it.getKind() != TypeKind.ERROR && !javac.isEvent(it))
                .findFirst();
    }

    private List<? extends Element> parametersOf(ExpressionTree argument, Scope scope) {
        return switch (argument) {
            case LambdaExpressionTree lambda -> lambda.getParameters().stream()
                    .map(it -> javac.elementOf(scope.at(lambda).at(it)))
                    .toList();
            case MemberReferenceTree reference
                    when javac.elementOf(scope.at(reference)) instanceof ExecutableElement method -> method.getParameters();
            default -> List.of();
        };
    }

    private String printed(TypeElement type, List<ExecutableElement> constructors) {
        return constructors.stream()
                .map(it -> it.getParameters().stream()
                        .map(parameter -> javac.printedName(parameter.asType()) + " " + parameter.getSimpleName())
                        .collect(Collectors.joining(", ", type.getSimpleName() + "(", ")")))
                .collect(Collectors.joining(", "));
    }

    private boolean isBrowserSide(TypeMirror type) {
        return javac.isAssignable(type, Handler.class.getName())
               && !javac.isAssignable(type, ServerSide.class.getName());
    }
}
