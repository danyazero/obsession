package ua.danyazero.obsession.api.list;

import java.util.function.Function;

public interface Edit<T> {

    @EditStep(EditStep.Kind.CHANGE)
    <V> Edit<T> with(Function<T, V> field, V value);

    @EditStep(EditStep.Kind.VALUE)
    T value();

    @EditStep(EditStep.Kind.SAVE)
    void save();
}
