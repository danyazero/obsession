package ua.danyazero.obsession.blueprint.action;

import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;

import ua.danyazero.obsession.blueprint.Position;

public record Action(
    String name,
    Position position,
    List<ActionVariable> dependencies,
    List<ActionVariable> arguments,
    List<CodePart> code,
    String valueType,
    ActionResult result
) {

    public Action {
        dependencies = List.copyOf(dependencies);
        arguments = List.copyOf(arguments);
        code = List.copyOf(code);
        if (dependencies.isEmpty()) {
            throw new IllegalArgumentException("The action " + name + " uses at least one dependency");
        }
        if (code.isEmpty()) {
            throw new IllegalArgumentException("The action " + name + " has code");
        }
        if ("void".equals(valueType)) {
            throw new IllegalArgumentException("The value of the action " + name + " is not void");
        }
        if (valueType == null && !(result instanceof ActionResult.None)) {
            throw new IllegalArgumentException("The action " + name + " is a statement, so it has no result");
        }
        var keys = new HashSet<String>();
        for (var variable : Stream.concat(dependencies.stream(), arguments.stream()).toList()) {
            if (!keys.add(variable.key())) {
                throw new IllegalArgumentException("The action " + name + " has the variable " + variable.key() + " two times");
            }
        }
        if (result instanceof ActionResult.Written(var key)
                && dependencies.stream().anyMatch(it -> it.key().equals(key))) {
            throw new IllegalArgumentException("The action " + name + " writes its dependency " + key);
        }

        for (var it : code) {
            if (it instanceof CodePart.Variable variable && !keys.contains(variable.key())) {
                throw new IllegalArgumentException("The action " + name + " uses the unknown variable " + variable.key());
            }
        }
    }

    public boolean isStatement() {
        return valueType == null;
    }

    public String content() {
        return contentOf(dependencies, arguments, code, valueType, result);
    }

    public static String contentOf(
        List<ActionVariable> dependencies,
        List<ActionVariable> arguments,
        List<CodePart> code,
        String valueType,
        ActionResult result
    ) {
        var dependencyKeys = dependencies.stream().map(ActionVariable::key).toList();
        var content = new StringBuilder();
        for (var dependency : dependencies) {
            content.append("dependency ").append(dependency.type()).append('\0');
        }
        for (var argument : arguments) {
            content.append("argument ").append(argument.key()).append(' ').append(argument.type()).append('\0');
        }
        for (var part : code) {
            switch (part) {
                case CodePart.Text(var text) -> content.append(text);
                case CodePart.Variable(var key) when dependencyKeys.contains(key) ->
                        content.append("\0#").append(dependencyKeys.indexOf(key)).append('\0');
                case CodePart.Variable(var key) -> content.append('\0').append(key).append('\0');
            }
        }
        content.append("\0value ").append(valueType == null ? "" : valueType);
        content.append("\0result ").append(switch (result) {
            case ActionResult.None ignored -> "none";
            case ActionResult.Value ignored -> "value";
            case ActionResult.Written(var key) -> "written " + key;
        });

        return content.toString();
    }
}
