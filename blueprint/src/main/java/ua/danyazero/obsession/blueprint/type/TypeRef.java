package ua.danyazero.obsession.blueprint.type;

import java.util.List;
import java.util.stream.Collectors;

public sealed interface TypeRef {

    TypeRef OBJECT = declared("java.lang", "Object");

    record Primitive(PrimitiveKind kind) implements TypeRef { }

    record Declared(String packageName, String name, List<TypeRef> arguments) implements TypeRef {

        public Declared {
            arguments = List.copyOf(arguments);
        }

        public String qualifiedName() {
            return packageName.isEmpty() ? name : packageName + "." + name;
        }
    }

    record Array(TypeRef component) implements TypeRef { }

    record Wildcard(WildcardBound bound, TypeRef type) implements TypeRef {

        public boolean isUnbounded() {
            return bound == WildcardBound.EXTENDS && type.equals(OBJECT);
        }
    }

    record Null() implements TypeRef { }

    static TypeRef declared(String packageName, String name, TypeRef... arguments) {
        return new Declared(packageName, name, List.of(arguments));
    }

    static TypeRef reactiveList(TypeRef item) {
        return declared("ua.danyazero.obsession.api.list", "ReactiveList", item);
    }

    default boolean isReactiveList() {
        return this instanceof Declared declared
               && declared.qualifiedName().equals("ua.danyazero.obsession.api.list.ReactiveList");
    }

    default boolean isConvertedTo(TypeRef target) {
        if (this instanceof Null) return true;

        return (this instanceof Primitive || target instanceof Primitive) && !equals(target);
    }

    default String text() {
        return switch (this) {
            case Primitive(var kind) -> kind.keyword();
            case Declared declared when declared.arguments().isEmpty() -> declared.qualifiedName();
            case Declared declared -> declared.arguments().stream()
                    .map(TypeRef::text)
                    .collect(Collectors.joining(", ", declared.qualifiedName() + "<", ">"));
            case Array(var component) -> component.text() + "[]";
            case Wildcard wildcard when wildcard.isUnbounded() -> "?";
            case Wildcard(var bound, var type) -> "? " + bound.keyword() + " " + type.text();
            case Null ignored -> "null";
        };
    }
}
