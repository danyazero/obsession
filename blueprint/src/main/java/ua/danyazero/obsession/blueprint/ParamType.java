package ua.danyazero.obsession.blueprint;

public sealed interface ParamType {

    record StringType() implements ParamType { }

    record IntType() implements ParamType { }

    record LongType() implements ParamType { }

    record BooleanType() implements ParamType { }

    record EnumType(String qualifiedName) implements ParamType { }
}
