package ua.danyazero.obsession.analyzer;

import com.sun.source.util.Trees;

import javax.lang.model.element.Element;
import javax.lang.model.element.Name;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;

public class Javac {
    private final Trees trees;
    private final Types types;
    private final Elements elements;

    public Javac(Trees trees, Types types, Elements elements) {
        this.trees = trees;
        this.types = types;
        this.elements = elements;
    }

    public TypeMirror typeOf(Scope scope) {
        return trees.getTypeMirror(scope.path());
    }

    public TypeElement typeOf(Element element) {
        if (element instanceof TypeElement type) return type;

        throw new IllegalStateException("Expected a type declaration, but got " + element.getKind() + ": " + element);
    }

    public Name nameOf(Scope scope) {
        return trees.getElement(scope.path()).getSimpleName();
    }

    public Element elementOf(Scope scope) {
        return trees.getElement(scope.path());
    }

    public boolean isIntegral(TypeMirror type) {
        return switch (unboxed(type).getKind()) {
            case INT, LONG, SHORT, BYTE -> true;
            default -> false;
        };
    }

    public boolean isString(Scope scope) {
        var type = typeOf(scope);

        return type != null && isString(type);
    }

    public boolean isFloating(TypeMirror type) {
        return switch (unboxed(type).getKind()) {
            case DOUBLE, FLOAT -> true;
            default -> false;
        };
    }

    public boolean isString(TypeMirror type) {
        return types.isSameType(type, elements.getTypeElement("java.lang.String").asType());
    }

    private TypeMirror unboxed(TypeMirror type) {
        try {
            return type.getKind() == TypeKind.DECLARED ? types.unboxedType(type) : type;
        } catch (IllegalArgumentException notBoxed) {
            return type;
        }
    }

}
