package ua.danyazero.obsession.api.list;

import ua.danyazero.obsession.api.view.Element;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

public interface ReactiveList<T> extends List<T> {

    @SafeVarargs
    static <T> ReactiveList<T> of(T... items) {
        return new ArrayReactiveList<>(Arrays.asList(items));
    }

    static <T> ReactiveList<T> copyOf(Collection<? extends T> items) {
        return new ArrayReactiveList<>(items == null ? List.of() : items);
    }

    @ListStep(ListStep.Kind.WHERE)
    ReactiveList<T> where(Predicate<? super T> predicate);

    @ListStep(ListStep.Kind.SORTED_BY)
    <K extends Comparable<? super K>> ReactiveList<T> sortedBy(Function<? super T, ? extends K> field);

    @Override
    @ListStep(ListStep.Kind.REVERSED)
    ReactiveList<T> reversed();

    @Override
    @ListReads(ListReads.Kind.SIZE)
    int size();

    @Override
    @ListReads(ListReads.Kind.EMPTY)
    boolean isEmpty();

    @ListReads(ListReads.Kind.COUNT)
    int count(Predicate<? super T> predicate);

    @Override
    @ListActions(ListActions.Kind.ADD)
    boolean add(T value);

    ReactiveEach<T> each(Function<? super T, ?> key, Function<? super Ref<T>, ? extends Element> factory);

    ReactiveEach<T> each(Function<? super Ref<T>, ? extends Element> factory);
}
