package ua.danyazero.obsession.analyzer.lowering;

import ua.danyazero.obsession.blueprint.ComponentBlueprint;
import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.HeadBlueprint;
import ua.danyazero.obsession.blueprint.HeadUnit;

final class LoweredUnits {

    private LoweredUnits() { }

    static ComponentBlueprint componentOf(LoweredUnit lowered) {
        return ((ComponentUnit) lowered.unit()).blueprint();
    }

    static HeadBlueprint headOf(LoweredUnit lowered) {
        return ((HeadUnit) lowered.unit()).blueprint();
    }
}
