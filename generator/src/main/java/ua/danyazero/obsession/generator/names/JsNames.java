package ua.danyazero.obsession.generator.names;

import ua.danyazero.obsession.plan.Address;

import java.util.regex.Pattern;

public final class JsNames {

    private static final Pattern SYNTHETIC = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*\\$[0-9]+");

    private JsNames() { }

    public static String state(String field) {
        return "$" + requireJava(field);
    }

    public static String local(String name) {
        if (SYNTHETIC.matcher(name).matches()) return name;

        return requireJava(name) + "$";
    }

    public static String status(String handler) {
        return "status$" + requireJava(handler);
    }

    public static String method(String name) {
        return "method$" + requireJava(name);
    }

    public static String function(String owner, String name) {
        return requireJava(owner.substring(owner.lastIndexOf('.') + 1)) + "$" + requireJava(name);
    }

    public static String query(String field) {
        return "query$" + requireJava(field);
    }

    public static String widget(String field) {
        return "widget$" + requireJava(field);
    }

    public static String element(Address address) {
        return "e" + address.value();
    }

    public static String choice(Address address, int event) {
        return "h" + address.value() + "_" + event;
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
