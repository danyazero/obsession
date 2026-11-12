package ua.danyazero.obsession.api.list;

import ua.danyazero.obsession.api.view.ReactiveChild;

public interface ReactiveEach<T> extends ReactiveChild {

    ReactiveEach<T> empty(ReactiveChild whenEmpty);
}
