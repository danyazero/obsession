package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.Unit;

public sealed interface Lookup {

    record Found(Unit unit) implements Lookup { }

    record Missing() implements Lookup { }

    record Broken(String reason) implements Lookup { }

}
