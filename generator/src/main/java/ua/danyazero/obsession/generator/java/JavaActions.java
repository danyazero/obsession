package ua.danyazero.obsession.generator.java;

import ua.danyazero.obsession.blueprint.action.Action;
import ua.danyazero.obsession.blueprint.action.ActionResult;
import ua.danyazero.obsession.blueprint.action.ActionVariable;
import ua.danyazero.obsession.blueprint.action.CodePart;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.generator.names.ClassName;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.stream.Stream;

public final class JavaActions {

    private static final String RUNTIME = "ua.danyazero.obsession.runtime.";

    private final JavaWriter java;
    private final Map<TypeRef, String> typeConstants = new HashMap<>();

    private JavaActions(ClassName name) {
        this.java = new JavaWriter(name);
    }

    public static String print(String component, List<Action> actions) {
        if (actions.isEmpty()) {
            throw new IllegalArgumentException("The actions class is printed for a component with actions, but " + component + " has none");
        }

        var names = new HashSet<String>();
        for (var action : actions) {
            if (!names.add(action.name())) {
                throw new IllegalArgumentException("The component " + component + " has the action " + action.name() + " more than one time");
            }
        }

        var name = ClassName.actions(component);
        var printer = new JavaActions(name);
        printer.invokers(name, actions);
        for (var action : actions) {
            printer.java.newLine();
            printer.action(action);
            printer.java.newLine();
            printer.invoker(action);
        }

        return printer.java.finish();
    }

    private void invokers(ClassName name, List<Action> actions) {
        java.implement(RUNTIME + "Actions");
        var map = java.type("java.util.Map");

        java.line("@Override");
        java.open("public " + map + "<String, " + java.type(RUNTIME + "Invoker") + "> invokers() {");
        java.line("return " + map + ".ofEntries(");
        for (int i = 0; i < actions.size(); i++) {
            var action = actions.get(i);
            java.line("        " + map + ".entry(" + JavaWriter.string(action.name()) + ", " + name.simpleName() + "::" + method(action) + "$invoke)"
                      + (i < actions.size() - 1 ? "," : ");"));
        }
        java.close("}");
    }

    private void action(Action action) {
        var parameters = new StringJoiner(", ");
        for (var variable : Stream.concat(action.dependencies().stream(), action.arguments().stream()).toList()) {
            parameters.add(java.type(variable.type()) + " " + parameter(variable.key()));
        }
        var type = action.isStatement() ? "void" : java.type(action.valueType());

        java.open("private static " + type + " " + method(action) + "(" + parameters + ") throws " + java.type("java.lang.Exception") + " {");
        if (!action.isStatement()) java.write("return ");
        java.code(code(action.code()));
        java.write(";");
        java.newLine();
        java.close("}");
    }

    private void invoker(Action action) {
        var values = new StringJoiner(", ");
        for (var dependency : action.dependencies()) {
            values.add("dependencies.get(" + erasure(dependency.type()) + ".class)");
        }
        for (var argument : action.arguments()) {
            values.add("args.get(" + JavaWriter.string(argument.key()) + ", " + typeValue(argument) + ")");
        }
        var call = method(action) + "(" + values + ")";
        var result = java.type(RUNTIME + "RunResult");

        java.open("private static " + result + " " + method(action) + "$invoke("
                  + java.type(RUNTIME + "Arguments") + " args, "
                  + java.type(RUNTIME + "Dependencies") + " dependencies) throws " + java.type("java.lang.Exception") + " {");
        switch (action.result()) {
            case ActionResult.None ignored -> java.line(call + ";").line("return " + result + ".NONE;");
            case ActionResult.Value ignored -> java.line("return new " + result + ".Value(" + call + ");");
            case ActionResult.Written(var key) ->
                    java.line("return new " + result + ".Written(" + JavaWriter.string(key) + ", " + call + ");");
        }
        java.close("}");
    }

    private String typeValue(ActionVariable argument) {
        return switch (argument.type()) {
            case TypeRef.Declared type when isGeneric(type) ->
                    typeConstants.computeIfAbsent(type, it -> java.constant(java.type("java.lang.reflect.Type"), parameterized(type)));
            case TypeRef type when isGeneric(type) ->
                    throw new IllegalArgumentException("The argument " + argument.key() + " has the generic array type " + type.text() + ", which the server cannot read");
            case TypeRef type -> java.type(type) + ".class";
        };
    }

    private String parameterized(TypeRef.Declared type) {
        var values = new StringJoiner(", ");
        values.add(java.raw(type) + ".class");
        for (var argument : type.arguments()) {
            values.add(typeArgumentValue(argument));
        }

        return java.type(RUNTIME + "Types") + ".of(" + values + ")";
    }

    private String typeArgumentValue(TypeRef argument) {
        return switch (argument) {
            case TypeRef.Wildcard(var ignored, var limit) -> typeArgumentValue(limit);
            case TypeRef.Declared type when isGeneric(type) -> parameterized(type);
            case TypeRef type when isGeneric(type) ->
                    throw new IllegalArgumentException("The type argument " + type.text() + " is a generic array, which the server cannot read");
            case TypeRef type -> java.type(type) + ".class";
        };
    }

    private static boolean isGeneric(TypeRef type) {
        return switch (type) {
            case TypeRef.Declared declared -> !declared.arguments().isEmpty();
            case TypeRef.Array(var component) -> isGeneric(component);
            case TypeRef.Primitive ignored -> false;
            case TypeRef.Wildcard ignored -> false;
            case TypeRef.Null ignored -> false;
        };
    }

    private static String code(List<CodePart> parts) {
        var code = new StringBuilder();
        for (var part : parts) {
            switch (part) {
                case CodePart.Text text -> code.append(text.text());
                case CodePart.Variable variable -> code.append(parameter(variable.key()));
            }
        }

        return code.toString();
    }

    private static String method(Action action) {
        return action.name();
    }

    private static String parameter(String key) {
        return key + "$";
    }

    private String erasure(TypeRef type) {
        return type instanceof TypeRef.Declared declared ? java.raw(declared) : java.type(type);
    }
}
