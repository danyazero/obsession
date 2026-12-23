package ua.danyazero.obsession.api.list;

import ua.danyazero.obsession.api.view.Element;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

public interface ReactiveList<T> extends Iterable<T> {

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

    @ListStep(ListStep.Kind.REVERSED)
    ReactiveList<T> reversed();

    @ListReads(ListReads.Kind.SIZE)
    int size();

    @ListReads(ListReads.Kind.EMPTY)
    boolean isEmpty();

    @ListReads(ListReads.Kind.COUNT)
    int count(Predicate<? super T> predicate);

    @ListReads(ListReads.Kind.SUM_OF_INT)
    int sumOfInt(ToIntFunction<? super T> value);

    @ListReads(ListReads.Kind.SUM_OF_DOUBLE)
    double sumOfDouble(ToDoubleFunction<? super T> value);

    @ListChanges(ListChanges.Kind.ADD)
    boolean add(T value);

    @ListChanges(ListChanges.Kind.CLEAR)
    void clear();

    @ListChanges(ListChanges.Kind.REMOVE_IF)
    boolean removeIf(Predicate<? super T> predicate);

    ReactiveEach<T> each(Function<? super T, ?> key, Function<? super Ref<T>, ? extends Element> factory);

    ReactiveEach<T> each(Function<? super Ref<T>, ? extends Element> factory);

    List<T> toList();
}
