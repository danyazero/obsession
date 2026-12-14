package ua.danyazero.obsession.blueprint.action;

public sealed interface ActionResult {

    ActionResult NONE = new None();
    ActionResult VALUE = new Value();

    record None() implements ActionResult { }

    record Value() implements ActionResult { }

    record Written(String key) implements ActionResult { }
}
