package ua.danyazero.obsession.blueprint;

@FunctionalInterface
public interface UnitLookup {

    UnitLookup EMPTY = qualifiedName -> new LookupResult.Missing();

    LookupResult find(String qualifiedName);
}
