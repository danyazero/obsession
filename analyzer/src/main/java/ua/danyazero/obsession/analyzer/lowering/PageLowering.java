package ua.danyazero.obsession.analyzer.lowering;

import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.api.Bound;
import ua.danyazero.obsession.api.NotRequired;
import ua.danyazero.obsession.api.Page;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.PageConfig;
import ua.danyazero.obsession.blueprint.PageParam;
import ua.danyazero.obsession.blueprint.ParamType;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;

import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

class PageLowering {

    private final Javac javac;
    private final Diagnostics diagnostics;

    PageLowering(Javac javac, Diagnostics diagnostics) {
        this.javac = javac;
        this.diagnostics = diagnostics;
    }

    PageConfig lower(TypeElement type) {
        var page = type.getAnnotation(Page.class);
        if (page == null) return null;

        reportBoundFields(type);
        if (!PageConfig.isPath(page.path())) {
            diagnostics.error(javac.pathOf(type), ErrorCode.PAGE_PATH_INVALID, nameOf(type), page.path());
            return new PageConfig(page.path(), page.title(), page.lang(), List.of());
        }

        var pathParams = PageConfig.pathParams(page.path());
        reportDuplicates(type, pathParams);
        var params = constructorOf(type)
                .map(constructor -> paramsOf(type, constructor, pathParams))
                .orElse(List.of());

        return new PageConfig(page.path(), page.title(), page.lang(), params);
    }

    private Optional<ExecutableElement> constructorOf(TypeElement type) {
        var constructors = ElementFilter.constructorsIn(type.getEnclosedElements()).stream()
                .filter(it -> !it.getModifiers().contains(Modifier.PRIVATE))
                .toList();

        if (constructors.isEmpty() || type.getModifiers().contains(Modifier.ABSTRACT)) {
            diagnostics.error(javac.pathOf(type), ErrorCode.PAGE_CONSTRUCTOR_MISSING, nameOf(type));
            return Optional.empty();
        }
        if (constructors.size() > 1) {
            diagnostics.error(javac.pathOf(type), ErrorCode.PAGE_CONSTRUCTOR_AMBIGUOUS, nameOf(type), constructors.size());
            return Optional.empty();
        }

        return Optional.of(constructors.getFirst());
    }

    private List<PageParam> paramsOf(TypeElement type, ExecutableElement constructor, List<String> pathParams) {
        var params = new ArrayList<PageParam>();
        for (var parameter : constructor.getParameters()) {
            var name = parameter.getSimpleName().toString();
            var source = sourceOf(type, parameter, pathParams.contains(name));
            typeOf(type, parameter).ifPresent(it -> params.add(new PageParam(name, source, it)));
        }

        var names = constructor.getParameters().stream()
                .map(it -> it.getSimpleName().toString())
                .toList();
        for (var name : pathParams.stream().distinct().toList()) {
            if (!names.contains(name)) {
                diagnostics.error(javac.pathOf(type), ErrorCode.PAGE_PATH_PARAM_UNKNOWN, nameOf(type), name);
            }
        }

        return params;
    }

    private PageParam.Source sourceOf(TypeElement type, VariableElement parameter, boolean isInPath) {
        var notRequired = parameter.getAnnotation(NotRequired.class) != null;
        var name = parameter.getSimpleName().toString();
        if (isInPath) {
            if (notRequired) {
                diagnostics.error(javac.pathOf(parameter), ErrorCode.PAGE_PARAM_NOT_REQUIRED_PATH, name, nameOf(type));
            }
            return PageParam.Source.PATH;
        }
        if (!notRequired) return PageParam.Source.QUERY;

        var declared = parameter.asType();
        if (declared.getKind().isPrimitive()) {
            diagnostics.error(javac.pathOf(parameter), ErrorCode.PAGE_PARAM_NOT_REQUIRED_PRIMITIVE, name, nameOf(type),
                    javac.printedName(declared), javac.printedName(javac.boxed(declared)));
        }

        return PageParam.Source.OPTIONAL_QUERY;
    }

    private Optional<ParamType> typeOf(TypeElement type, VariableElement parameter) {
        var declared = parameter.asType();
        var unboxed = javac.unboxed(declared);
        var param = switch (unboxed.getKind()) {
            case INT -> new ParamType.IntType();
            case LONG -> new ParamType.LongType();
            case BOOLEAN -> new ParamType.BooleanType();
            default -> declaredTypeOf(declared);
        };

        if (param == null) {
            diagnostics.error(javac.pathOf(parameter), ErrorCode.PAGE_PARAM_TYPE,
                    parameter.getSimpleName().toString(), nameOf(type), javac.printedName(declared));
            return Optional.empty();
        }

        return Optional.of(param);
    }

    private ParamType declaredTypeOf(TypeMirror type) {
        if (type.getKind() != TypeKind.DECLARED) return null;
        if (javac.isEnum(type)) return new ParamType.EnumType(javac.erasedName(type));

        return javac.erasedName(type).equals("java.lang.String") ? new ParamType.StringType() : null;
    }

    private static String nameOf(TypeElement type) {
        return type.getQualifiedName().toString();
    }

    private void reportBoundFields(TypeElement type) {
        for (var field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
            if (field.getAnnotation(Bound.class) != null) {
                diagnostics.error(javac.pathOf(field), ErrorCode.PAGE_BOUND, nameOf(type), field.getSimpleName().toString());
            }
        }
    }

    private void reportDuplicates(TypeElement type, List<String> pathParams) {
        var seen = new HashSet<String>();
        for (var name : pathParams) {
            if (!seen.add(name)) {
                diagnostics.error(javac.pathOf(type), ErrorCode.PAGE_PATH_PARAM_DUPLICATE, nameOf(type), name);
            }
        }
    }
}
