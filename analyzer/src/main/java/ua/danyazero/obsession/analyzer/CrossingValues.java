package ua.danyazero.obsession.analyzer;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.RecordComponentElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.ExecutableType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.WildcardType;
import java.util.HashSet;
import java.util.Set;

public final class CrossingValues {

    private final Javac javac;

    public CrossingValues(Javac javac) {
        this.javac = javac;
    }

    public boolean contains(TypeMirror type) {
        return contains(type, new HashSet<>());
    }

    private boolean contains(TypeMirror type, Set<String> records) {
        if (type.getKind() == TypeKind.ERROR) return true;
        if (type instanceof WildcardType wildcard) {
            return wildcard.getExtendsBound() != null && contains(wildcard.getExtendsBound(), records);
        }
        if (javac.isPrimitiveOrString(type) || javac.isEnum(type) || javac.isTime(type)) return true;
        if (!(type instanceof DeclaredType declared) || !(declared.asElement() instanceof TypeElement element)) return false;
        if (javac.isList(type) || javac.isReactiveList(type)) {
            return !declared.getTypeArguments().isEmpty() && contains(declared.getTypeArguments().getFirst(), records);
        }
        if (element.getKind() != ElementKind.RECORD || javac.isComponent(type)) return false;
        if (!records.add(type.toString())) return true;

        return element.getRecordComponents().stream()
                .allMatch(it -> contains(typeOf(it, type), records));
    }

    private TypeMirror typeOf(RecordComponentElement component, TypeMirror owner) {
        return javac.memberTypeOf(owner, component.getAccessor()) instanceof ExecutableType accessor
                ? accessor.getReturnType()
                : component.asType();
    }
}
