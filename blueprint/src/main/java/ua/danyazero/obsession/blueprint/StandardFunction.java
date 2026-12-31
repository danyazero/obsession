package ua.danyazero.obsession.blueprint;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.stream.Collectors;

public enum StandardFunction {
    STRING_LENGTH(String.class, "length"),
    STRING_IS_EMPTY(String.class, "isEmpty"),
    STRING_CONTAINS(String.class, "contains", CharSequence.class),
    STRING_STARTS_WITH(String.class, "startsWith", String.class),
    STRING_ENDS_WITH(String.class, "endsWith", String.class),
    STRING_SUBSTRING_FROM(String.class, "substring", int.class),
    STRING_SUBSTRING(String.class, "substring", int.class, int.class),
    STRING_TRIM(String.class, "trim"),
    STRING_STRIP(String.class, "strip"),
    STRING_IS_BLANK(String.class, "isBlank"),
    STRING_TO_UPPER_CASE(String.class, "toUpperCase"),
    STRING_TO_LOWER_CASE(String.class, "toLowerCase"),
    STRING_EQUALS_IGNORE_CASE(String.class, "equalsIgnoreCase", String.class),
    STRING_EQUALS(String.class, "equals", Object.class),
    BYTE_PARSE_BYTE(Byte.class, "parseByte", String.class),
    BYTE_VALUE_OF(Byte.class, "valueOf", String.class),
    SHORT_PARSE_SHORT(Short.class, "parseShort", String.class),
    SHORT_VALUE_OF(Short.class, "valueOf", String.class),
    INTEGER_PARSE_INT(Integer.class, "parseInt", String.class),
    INTEGER_VALUE_OF(Integer.class, "valueOf", String.class),
    LONG_PARSE_LONG(Long.class, "parseLong", String.class),
    LONG_VALUE_OF(Long.class, "valueOf", String.class),
    FLOAT_PARSE_FLOAT(Float.class, "parseFloat", String.class),
    FLOAT_VALUE_OF(Float.class, "valueOf", String.class),
    DOUBLE_PARSE_DOUBLE(Double.class, "parseDouble", String.class),
    DOUBLE_VALUE_OF(Double.class, "valueOf", String.class),
    INTEGER_EQUALS(Integer.class, "equals", Object.class),
    LONG_EQUALS(Long.class, "equals", Object.class),
    DOUBLE_EQUALS(Double.class, "equals", Object.class),
    BOOLEAN_EQUALS(Boolean.class, "equals", Object.class),
    ENUM_EQUALS(Enum.class, "equals", Object.class),
    ENUM_NAME(Enum.class, "name");

    private final Class<?> owner;
    private final String method;
    private final List<Class<?>> parameters;
    private final boolean isStatic;

    StandardFunction(Class<?> owner, String method, Class<?>... parameters) {
        this.owner = owner;
        this.method = method;
        this.parameters = List.of(parameters);
        try {
            this.isStatic = Modifier.isStatic(owner.getMethod(method, parameters).getModifiers());
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(owner.getName() + " has no public method " + signature(), e);
        }
    }

    public Class<?> owner() {
        return owner;
    }

    public String method() {
        return method;
    }

    public List<Class<?>> parameters() {
        return parameters;
    }

    public boolean isStatic() {
        return isStatic;
    }

    public int arity() {
        return isStatic ? parameters.size() : parameters.size() + 1;
    }

    public String signature() {
        return method + parameters.stream()
                .map(Class::getSimpleName)
                .collect(Collectors.joining(", ", "(", ")"));
    }
}
