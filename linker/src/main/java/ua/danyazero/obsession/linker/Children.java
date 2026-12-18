package ua.danyazero.obsession.linker;

import ua.danyazero.obsession.blueprint.ExpressionMapper;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.ArrayList;
import java.util.List;

public class Children {

    private Children() { }

    public static List<Expression> of(Expression node) {
        var children = new ArrayList<Expression>();
        ExpressionMapper.map(node, child -> {
            children.add(child);
            return child;
        });

        return children;
    }

}
