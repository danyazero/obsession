package ua.danyazero.obsession.analyzer.lowering;

import java.util.List;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.util.ElementFilter;
import ua.danyazero.obsession.analyzer.Constructors;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.api.Load;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.Loader;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;

class LoaderLowering {

    private final Javac javac;
    private final Constructors constructors;
    private final Diagnostics diagnostics;

    LoaderLowering(Javac javac, Constructors constructors, Diagnostics diagnostics) {
        this.javac = javac;
        this.constructors = constructors;
        this.diagnostics = diagnostics;
    }

    List<Loader> lower(TypeElement type) {
        var loaders = ElementFilter.methodsIn(type.getEnclosedElements()).stream()
                .filter(LoaderLowering::isLoader)
                .toList();

        for (var loader : loaders) {
            check(type, loader);
        }
        reportInherited(type);

        return loaders.stream()
                .map(this::lowerLoader)
                .toList();
    }

    private void check(TypeElement type, ExecutableElement loader) {
        var path = javac.pathOf(loader);
        var name = loader.getSimpleName().toString();
        if (loader.getReturnType().getKind() != TypeKind.VOID) {
            diagnostics.error(path, ErrorCode.COMPONENT_LOADER_NOT_VOID, name);
        }
        if (loader.getModifiers().contains(Modifier.STATIC)) {
            diagnostics.error(path, ErrorCode.COMPONENT_LOADER_STATIC, name);
        }
        if (loader.getModifiers().contains(Modifier.PRIVATE)) {
            diagnostics.error(path, ErrorCode.COMPONENT_LOADER_PRIVATE, name);
        }
        if (isOverloaded(type, loader)) {
            diagnostics.error(path, ErrorCode.COMPONENT_LOADER_OVERLOADED, name);
        }
        LoaderMisuses.report(type, loader, javac, constructors, diagnostics);
    }

    private Loader lowerLoader(ExecutableElement method) {
        var dependencies = method.getParameters().stream()
                .map(it -> javac.erasedName(it.asType()))
                .toList();

        return new Loader(method.getSimpleName().toString(), dependencies);
    }

    static boolean isLoader(ExecutableElement method) {
        return method.getAnnotation(Load.class) != null;
    }

    private static boolean isOverloaded(TypeElement type, ExecutableElement loader) {
        return ElementFilter.methodsIn(type.getEnclosedElements()).stream()
                .filter(it -> it.getSimpleName().contentEquals(loader.getSimpleName()))
                .count() > 1;
    }

    private void reportInherited(TypeElement type) {
        var parent = type.getSuperclass();
        while (parent instanceof DeclaredType declared && declared.asElement() instanceof TypeElement element) {
            for (var method : ElementFilter.methodsIn(element.getEnclosedElements())) {
                if (isLoader(method)) {
                    diagnostics.error(javac.pathOf(type), ErrorCode.COMPONENT_LOADER_INHERITED,
                            method.getSimpleName().toString(), element.getQualifiedName().toString());
                }
            }
            parent = element.getSuperclass();
        }
    }
}
