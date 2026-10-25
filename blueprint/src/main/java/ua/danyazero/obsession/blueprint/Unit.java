package ua.danyazero.obsession.blueprint;

public sealed interface Unit permits ComponentUnit {
    String qualifiedName();
}