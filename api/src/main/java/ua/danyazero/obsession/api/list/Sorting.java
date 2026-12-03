package ua.danyazero.obsession.api.list;

import java.util.Comparator;
import java.util.function.Function;

final class Sorting {

    private Sorting() { }

    static <T, K extends Comparable<? super K>>Comparator<T> byField(Function<? super T, ? extends K> field) {
        return Comparator.comparing(field, Comparator.nullsLast(Comparator.naturalOrder()));
    }
}
