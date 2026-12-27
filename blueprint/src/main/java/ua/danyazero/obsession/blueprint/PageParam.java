package ua.danyazero.obsession.blueprint;

import java.util.Objects;

public record PageParam(String name, Source source, ParamType type) {

    public PageParam {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(type, "type");
    }

    public enum Source {
        PATH,
        QUERY,
        OPTIONAL_QUERY
    }
}
