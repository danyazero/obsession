package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.FunctionCall;
import ua.danyazero.obsession.blueprint.expression.SharedConstant;
import ua.danyazero.obsession.generator.names.JsNames;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class Functions {

    private record Declaration(String owner, String name, Position position) { }

    private final Map<Declaration, String> names = new LinkedHashMap<>();
    private final List<FunctionCall> used = new ArrayList<>();

    String name(FunctionCall call) {
        var declaration = new Declaration(call.owner(), call.name(), call.function().position());
        var known = names.get(declaration);
        if (known != null) return known;

        var name = JsNames.function(call.owner(), call.name());
        var free = name;
        for (int i = 2; names.containsValue(free); i++) {
            free = name + "$" + i;
        }
        names.put(declaration, free);
        used.add(call);

        return free;
    }

    void print(JsWriter js, JsStatements statements) {
        for (int i = 0; i < used.size(); i++) {
            var call = used.get(i);
            var parameters = new ArrayList<String>();
            if (readsConstants(call)) parameters.add("u");
            parameters.addAll(JsExpressions.names(call.function().parameters()));

            js.write("const " + name(call) + " = ");
            statements.plain(js, parameters, call.function().body());
            js.line(";");
        }
    }

    static boolean readsConstants(FunctionCall call) {
        return UnitExpressions.in(call.function().body()).stream().anyMatch(Functions::isConstantRead);
    }

    private static boolean isConstantRead(Expression expression) {
        return expression instanceof SharedConstant
               || expression instanceof FunctionCall call && readsConstants(call);
    }
}
