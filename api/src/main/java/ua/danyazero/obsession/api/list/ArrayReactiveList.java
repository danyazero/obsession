package ua.danyazero.obsession.api.list;

import ua.danyazero.obsession.api.view.Element;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

final class ArrayReactiveList<T> implements ReactiveList<T> {

    private final List<T> items;

    ArrayReactiveList(Collection<? extends T> items) {
        this.items = new ArrayList<>(nonNull(items));
    }

    @Override
    public Iterator<T> iterator() {
        return Collections.unmodifiableList(items).iterator();
    }

    @Override
    public int size() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        return items.isEmpty();
    }

    @Override
    public boolean add(T value) {
        return items.add(nonNull(value));
    }

    @Override
    public void clear() {
        items.clear();
    }

    @Override
    public boolean removeIf(Predicate<? super T> predicate) {
        return items.removeIf(predicate);
    }

    @Override
    public ReactiveList<T> where(Predicate<? super T> predicate) {
        return new ArrayReactiveList<>(items.stream().filter(predicate).toList());
    }

    @Override
    public <K extends Comparable<? super K>> ReactiveList<T> sortedBy(Function<? super T, ? extends K> field) {
        return new ArrayReactiveList<>(items.stream().sorted(Sorting.byField(field)).toList());
    }

    @Override
    public ReactiveList<T> reversed() {
        return new ArrayReactiveList<>(items.reversed());
    }

    @Override
    public int count(Predicate<? super T> predicate) {
        return (int) items.stream().filter(predicate).count();
    }

    @Override
    public int sumOfInt(ToIntFunction<? super T> value) {
        var sum = 0;
        for (var item : items) sum += value.applyAsInt(item);

        return sum;
    }

    @Override
    public double sumOfDouble(ToDoubleFunction<? super T> value) {
        var sum = 0.0;
        for (var item : items) sum += value.applyAsDouble(item);

        return sum;
    }

    @Override
    public ReactiveEach<T> each(Function<? super T, ?> key, Function<? super Ref<T>, ? extends Element> factory) {
        throw new UnsupportedOperationException("each(...) is compiled into the page, so it can be invoked only in render()");
    }

    @Override
    public ReactiveEach<T> each(Function<? super Ref<T>, ? extends Element> factory) {
        throw new UnsupportedOperationException("each(...) is compiled into the page, so it can be invoked only in render()");
    }

    @Override
    public List<T> toList() {
        return List.copyOf(items);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ArrayReactiveList<?> list && items.equals(list.items);
    }

    @Override
    public int hashCode() {
        return items.hashCode();
    }

    @Override
    public String toString() {
        return items.toString();
    }

    private static <C extends Collection<?>> C nonNull(C items) {
        for (var item : items) nonNull(item);

        return items;
    }

    private static <T> T nonNull(T item) {
        return Objects.requireNonNull(item, "A ReactiveList cannot hold null");
    }
}
