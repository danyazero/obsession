package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.StandardFunction;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.StandardCall;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

class StandardLowering {

    private static final Set<String> OWNERS = Arrays.stream(StandardFunction.values())
            .map(StandardFunction::owner)
            .map(Class::getCanonicalName)
            .collect(Collectors.toUnmodifiableSet());

    private static final Map<Method, StandardFunction> FUNCTIONS = Arrays.stream(StandardFunction.values())
            .collect(Collectors.toUnmodifiableMap(StandardLowering::methodOf, Function.identity()));

    private static final Set<StandardFunction> NON_NULL_ARGUMENT = EnumSet.of(
            StandardFunction.STRING_CONTAINS, StandardFunction.STRING_STARTS_WITH, StandardFunction.STRING_ENDS_WITH,
            StandardFunction.FLOAT_PARSE_FLOAT, StandardFunction.FLOAT_VALUE_OF,
            StandardFunction.DOUBLE_PARSE_DOUBLE, StandardFunction.DOUBLE_VALUE_OF);

    private final Javac javac;
    private final ValueLowering values;
    private final NullChecks nulls;
    private final Diagnostics diagnostics;

    StandardLowering(Javac javac, ValueLowering values, NullChecks nulls, Diagnostics diagnostics) {
        this.javac = javac;
        this.values = values;
        this.nulls = nulls;
        this.diagnostics = diagnostics;
    }

    Expression lower(MethodInvocationTree invocation, MemberSelectTree select, Scope scope) {
        var method = javac.methodOf(scope);
        if (isValueOf(method)) return valueOf(invocation, scope);

        var function = FUNCTIONS.get(methodOf(method));
        if (function == null) {
            var owner = ownerOf(method);
            return diagnostics.error(scope.path(), ErrorCode.VALUE_STANDARD_CALL_UNSUPPORTED, signatureOf(method),
                    owner, supportedMethodsOf(owner));
        }

        var receiver = scope.at(select).at(select.getExpression());
        var arguments = new ArrayList<Expression>();
        if (!function.isStatic()) {
            arguments.add(nulls.checked(values.lower(select.getExpression(), scope.at(select)), receiver));
        }
        for (int i = 0; i < invocation.getArguments().size(); i++) {
            var argument = invocation.getArguments().get(i);
            var value = values.lowerAssigned(argument, method.getParameters().get(i).asType(), scope);
            arguments.add(NON_NULL_ARGUMENT.contains(function) ? nulls.checked(value, scope.at(argument)) : value);
        }
        if (arguments.stream().anyMatch(Expression::isError)) return Expression.ERROR;

        if (isEquals(function)) {
            var error = equalsError(invocation, receiver, scope.at(invocation.getArguments().getFirst()));
            if (error.isPresent()) return error.get();
        }

        return new StandardCall(function, arguments, javac.positionOf(scope.path()));
    }

    boolean isStandard(ExecutableElement method) {
        return OWNERS.contains(ownerOf(method));
    }

    private Expression valueOf(MethodInvocationTree invocation, Scope scope) {
        var text = values.lowerText(invocation.getArguments().getFirst(), scope);
        if (text.isError()) return Expression.ERROR;

        return Concat.join(Concat.string(""), text);
    }

    private Optional<Expression> equalsError(MethodInvocationTree invocation, Scope receiver, Scope argument) {
        var receiverType = javac.typeOf(receiver);
        var argumentType = javac.typeOf(argument);
        if (argumentType.getKind() == TypeKind.NULL || javac.isSameType(receiverType, javac.boxed(argumentType))) {
            return Optional.empty();
        }

        return Optional.of(diagnostics.error(argument.path(), ErrorCode.VALUE_EQUALS_TYPE_MISMATCH,
                invocation, javac.printedName(receiverType), javac.printedName(argumentType)));
    }

    private String ownerOf(ExecutableElement method) {
        return javac.erasedName(method.getEnclosingElement().asType());
    }

    private String supportedMethodsOf(String owner) {
        return Arrays.stream(StandardFunction.values())
                .filter(it -> isType(owner, it.owner()))
                .map(StandardFunction::signature)
                .collect(Collectors.joining(", "));
    }

    private static String signatureOf(ExecutableElement method) {
        return method.getSimpleName() + method.getParameters().stream()
                .map(it -> simpleName(it.asType()))
                .collect(Collectors.joining(", ", "(", ")"));
    }

    private static String simpleName(TypeMirror type) {
        return switch (type) {
            case DeclaredType declared -> declared.asElement().getSimpleName().toString();
            case ArrayType array -> simpleName(array.getComponentType()) + "[]";
            default -> type.toString();
        };
    }

    private Method methodOf(ExecutableElement method) {
        var parameters = method.getParameters().stream()
                .map(it -> javac.erasedName(it.asType()))
                .toList();

        return new Method(ownerOf(method), method.getSimpleName().toString(), parameters);
    }

    private static Method methodOf(StandardFunction function) {
        var parameters = function.parameters().stream()
                .map(Class::getCanonicalName)
                .toList();

        return new Method(function.owner().getCanonicalName(), function.method(), parameters);
    }

    private static boolean isEquals(StandardFunction function) {
        return function.method().equals("equals");
    }

    private boolean isValueOf(ExecutableElement method) {
        return method.getSimpleName().contentEquals("valueOf")
               && method.getParameters().size() == 1
               && method.getParameters().getFirst().asType().getKind() != TypeKind.ARRAY
               && isType(ownerOf(method), String.class);
    }

    private static boolean isType(String name, Class<?> type) {
        return name.equals(type.getCanonicalName());
    }

    private record Method(String owner, String name, List<String> parameters) { }
}
