package ua.danyazero.obsession.blueprint;

public sealed interface Target {

    String field();

    record Prop(String field) implements Target { }

    record StateSeed(String field) implements Target { }

    record Bound(String field) implements Target { }

}
