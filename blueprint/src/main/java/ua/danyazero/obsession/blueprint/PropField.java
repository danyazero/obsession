package ua.danyazero.obsession.blueprint;

import ua.danyazero.obsession.blueprint.type.TypeRef;

public record PropField(String name, TypeRef type, boolean isCallback) { }