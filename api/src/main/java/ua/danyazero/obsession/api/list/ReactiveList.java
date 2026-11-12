package ua.danyazero.obsession.api.list;

import ua.danyazero.obsession.api.view.Element;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

public interface ReactiveList<T> extends List<T> {

    ReactiveList<T> where(Predicate<? super T> predicate);

    <K extends Comparable<? super K>> ReactiveList<T> sortedBy(Function<? super T, ? extends K> field);

    @Override
    ReactiveList<T> reversed();

    int count(Predicate<? super T> predicate);

    ReactiveEach<T> each(Function<? super T, ?> key, Function<? super Ref<T>, ? extends Element> factory);
}
