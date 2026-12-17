package ua.danyazero.obsession.analyzer.lowering;

import java.util.List;

import ua.danyazero.obsession.blueprint.Unit;
import ua.danyazero.obsession.blueprint.action.Action;

public record LoweredUnit(Unit unit, List<Action> actions) {

    public LoweredUnit {
        actions = List.copyOf(actions);
    }
}
