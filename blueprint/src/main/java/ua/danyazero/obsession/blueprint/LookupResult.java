package ua.danyazero.obsession.blueprint;

public sealed interface LookupResult {

    record Found(Unit unit) implements LookupResult { }

    record Missing() implements LookupResult { }

    record Broken(String reason) implements LookupResult { }

}
