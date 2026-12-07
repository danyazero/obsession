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

    public static String derived(String name) {
        if (name.indexOf('$') < 0) return local(name);
        if (!isIdentifier(name)) {
            throw new IllegalArgumentException("A synthetic name is a java name with '$', but it is '" + name + "'");
        }

        return name;
    }

    public static String element(Address address) {
        return "e" + address.value();
    }

    private static String requireJava(String name) {
        if (!isIdentifier(name) || name.indexOf('$') >= 0) {
            throw new IllegalArgumentException("A java name without '$' is necessary, but it is '" + name + "'");
        }

        return name;
    }

    private static boolean isIdentifier(String name) {
        return !name.isEmpty()
               && Character.isJavaIdentifierStart(name.charAt(0))
               && name.chars().allMatch(Character::isJavaIdentifierPart);
    }
}
