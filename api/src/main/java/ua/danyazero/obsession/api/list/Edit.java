package ua.danyazero.obsession.api.list;

import ua.danyazero.obsession.blueprint.EditStepKind;

import java.util.function.Function;

public interface Edit<T> {

    @EditStep(EditStepKind.CHANGE)
    <V> Edit<T> with(Function<T, V> field, V value);

    @EditStep(EditStepKind.VALUE)
    T value();

    @EditStep(EditStepKind.SAVE)
    void save();
}
