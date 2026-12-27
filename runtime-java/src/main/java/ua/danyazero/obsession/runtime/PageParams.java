package ua.danyazero.obsession.runtime;

import java.util.function.Function;

public final class PageParams {

    private PageParams() { }

    public static <T> T path(PageRequest request, String name, Function<String, T> type) {
        var value = request.path(name);
        if (value == null) {
            throw new IllegalStateException("The route of the page has no path parameter '" + name + "'");
        }

        return parse(name, value, type);
    }

    public static <T> T query(PageRequest request, String name, Function<String, T> type) {
        var value = optionalQuery(request, name, type);
        if (value == null) {
            throw new PageParamException("The page needs the query parameter '" + name + "'");
        }

        return value;
    }

    public static <T> T optionalQuery(PageRequest request, String name, Function<String, T> type) {
        var values = request.query(name);
        if (values.size() > 1) {
            throw new PageParamException("The query parameter '" + name + "' has "
                                         + values.size() + " values, but the page takes one");
        }

        return values.isEmpty() ? null : parse(name, values.getFirst(), type);
    }

    public static String asString(String value) {
        return value;
    }

    public static int asInt(String value) {
        var number = Integer.parseInt(value);
        requireCanonical(value, Integer.toString(number));

        return number;
    }

    public static long asLong(String value) {
        var number = Long.parseLong(value);
        requireCanonical(value, Long.toString(number));

        return number;
    }

    public static boolean asBoolean(String value) {
        return switch (value) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException("A boolean is 'true' or 'false'");
        };
    }

    public static <E extends Enum<E>> Function<String, E> asEnum(Class<E> type) {
        return value -> Enum.valueOf(type, value);
    }

    private static <T> T parse(String name, String value, Function<String, T> type) {
        try {
            return type.apply(value);
        } catch (IllegalArgumentException e) {
            throw new PageParamException("The value of the page parameter '" + name + "' is not valid", e);
        }
    }

    private static void requireCanonical(String value, String canonical) {
        if (!value.equals(canonical)) {
            throw new IllegalArgumentException("The value is not written as '" + canonical + "'");
        }
    }
}
