package ua.danyazero.obsession.runtime;

import ua.danyazero.obsession.api.list.ReactiveList;

public class Lists {

    private Lists() { }

    public static<T> ReactiveList<T> orEmpty(ReactiveList<T> list) {
        return list == null ? ReactiveList.of() : list;
    }
}
