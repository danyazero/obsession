package ua.danyazero.obsession.api;

import ua.danyazero.obsession.api.view.ReactiveChild;
import ua.danyazero.obsession.api.view.StaticChild;

public record Text(String value)
        implements ReactiveChild, StaticChild {

    public static Text of(String value) { return new Text(value); }

    public static Text of(Integer value) { return new Text(value.toString()); }
}
