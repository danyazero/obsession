package ua.danyazero.obsession.api.list;

public interface Resource<T> extends ReactiveList<T> {

    @ListActions(ListActions.Kind.RELOAD)
    void reload();
}
