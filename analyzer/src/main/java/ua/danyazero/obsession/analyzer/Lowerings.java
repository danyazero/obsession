package ua.danyazero.obsession.analyzer;

import ua.danyazero.obsession.analyzer.lowering.AttributeLowering;
import ua.danyazero.obsession.analyzer.lowering.AttributesLowering;
import ua.danyazero.obsession.analyzer.lowering.ComponentLowering;
import ua.danyazero.obsession.analyzer.lowering.ComponentRefLowering;
import ua.danyazero.obsession.analyzer.lowering.HandlerLowering;
import ua.danyazero.obsession.analyzer.lowering.LiteralLowering;
import ua.danyazero.obsession.analyzer.lowering.MountLowering;
import ua.danyazero.obsession.analyzer.lowering.StatementLowering;
import ua.danyazero.obsession.analyzer.lowering.ValueLowering;
import ua.danyazero.obsession.analyzer.lowering.VariableLowering;
import ua.danyazero.obsession.analyzer.lowering.ViewLowering;
import ua.danyazero.obsession.analyzer.lowering.style.Styles;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.UnitLookup;

public final class Lowerings {

    private final ComponentLowering components;

    public Lowerings(Javac javac, Diagnostics diagnostics) {
        this(javac, UnitLookup.EMPTY, diagnostics);
    }

    public Lowerings(Javac javac, UnitLookup lookup, Diagnostics diagnostics) {
        var literals = new LiteralLowering(javac, diagnostics);
        var constructors = new Constructors(javac, lookup);
        var variables = new VariableLowering(javac, literals, constructors, diagnostics);
        var values = new ValueLowering(javac, variables, literals, diagnostics);
        var statements = new StatementLowering(javac, values, diagnostics);
        var handlers = new HandlerLowering(javac, values, variables, statements, diagnostics);
        var mounts = new MountLowering(javac, values, variables, diagnostics);
        var styles = new Styles(javac, values, diagnostics);
        var attributes = new AttributesLowering(new AttributeLowering(javac, values, handlers, mounts, diagnostics), styles, diagnostics);
        var views = new ViewLowering(javac, values, attributes, handlers, constructors, diagnostics);
        new ComponentRefLowering(javac, views, values, handlers, constructors, diagnostics);

        this.components = new ComponentLowering(javac, views, values, styles, constructors, diagnostics);
    }

    public ComponentLowering components() {
        return components;
    }

}
