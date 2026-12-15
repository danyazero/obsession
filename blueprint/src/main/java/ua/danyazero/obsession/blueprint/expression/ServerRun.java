package ua.danyazero.obsession.blueprint.expression;

import java.util.HashSet;
import java.util.List;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.RunArgument;
import ua.danyazero.obsession.blueprint.RunWrite;

public record ServerRun(
        String owner,
        String action,
        int request,
        int index,
        List<RunArgument> arguments,
        List<RunWrite> writes,
        boolean value,
        Position position
) implements Expression {

    public ServerRun {
        arguments = List.copyOf(arguments);
        writes = List.copyOf(writes);
        if (request < 0 || index < 0) {
            throw new IllegalArgumentException("The run " + action + " has the request " + request + " and the index " + index + ", which are not negative");
        }
        var keys = new HashSet<String>();
        for (var argument : arguments) {
            if (!keys.add(argument.key())) {
                throw new IllegalArgumentException("The run " + action + " has the argument " + argument.key() + " two times");
            }
        }
        keys.clear();
        for (var write : writes) {
            if (!keys.add(write.key())) {
                throw new IllegalArgumentException("The run " + action + " writes " + write.key() + " two times");
            }
        }
    }
}
