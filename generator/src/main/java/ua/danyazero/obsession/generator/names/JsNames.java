package ua.danyazero.obsession.generator.names;

import ua.danyazero.obsession.plan.Address;

public final class JsNames {

    private JsNames() { }

    public static String state(String field) {
        return "$" + requireJava(field);
    }

    public static String local(String name) {
        return requireJava(name) + "$";
    }

    public static String element(Address address) {
        return "e" + address.value();
    }

    public static String runtime(String  alias) {
        return "_" + alias;
    }

    private static String requireJava(String name) {
        if (
                name.isEmpty()
                || !Character.isJavaIdentifierStart(name.charAt(0))
                || name.indexOf('$') >= 0
                || !name.chars().allMatch(Character::isJavaIdentifierPart)
        ) {
            throw new IllegalArgumentException("A java name without '$' is necessary, but it is '" + name + "'");
        }

        return name;
    }
}
