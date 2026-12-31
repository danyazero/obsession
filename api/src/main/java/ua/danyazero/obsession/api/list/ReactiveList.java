package ua.danyazero.obsession.api.list;

import ua.danyazero.obsession.api.view.Element;
import ua.danyazero.obsession.blueprint.ListChangeKind;
import ua.danyazero.obsession.blueprint.ListReadKind;
import ua.danyazero.obsession.blueprint.ListStepKind;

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

    @ListStep(ListStepKind.WHERE)
    ReactiveList<T> where(Predicate<? super T> predicate);

    @ListStep(ListStepKind.SORTED_BY)
    <K extends Comparable<? super K>> ReactiveList<T> sortedBy(Function<? super T, ? extends K> field);

    @ListStep(ListStepKind.REVERSED)
    ReactiveList<T> reversed();

    @ListReads(ListReadKind.SIZE)
    int size();

    @ListReads(ListReadKind.EMPTY)
    boolean isEmpty();

    @ListReads(ListReadKind.COUNT)
    int count(Predicate<? super T> predicate);

    @ListReads(ListReadKind.SUM_OF_INT)
    int sumOfInt(ToIntFunction<? super T> value);

    @ListReads(ListReadKind.SUM_OF_DOUBLE)
    double sumOfDouble(ToDoubleFunction<? super T> value);

    @ListChanges(ListChangeKind.ADD)
    boolean add(T value);

    @ListChanges(ListChangeKind.CLEAR)
    void clear();

    @ListChanges(ListChangeKind.REMOVE_IF)
    boolean removeIf(Predicate<? super T> predicate);

    ReactiveEach<T> each(Function<? super T, ?> key, Function<? super Ref<T>, ? extends Element> factory);

    ReactiveEach<T> each(Function<? super Ref<T>, ? extends Element> factory);

    @ListReads(ListReadKind.TO_LIST)
    List<T> toList();
}
