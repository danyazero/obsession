package ua.danyazero.obsession.blueprint;

public record StatusOwner(Kind kind, String name) {

    public enum Kind {
        HANDLER,
        QUERY
    }

    public static StatusOwner handler(String name) {
        return new StatusOwner(Kind.HANDLER, name);
    }

    public static StatusOwner query(String name) {
        return new StatusOwner(Kind.QUERY, name);
    }

    public String ref() {
        return switch (kind) {
            case HANDLER -> "status:" + name;
            case QUERY -> "query:" + name + "#status";
        };
    }
}
