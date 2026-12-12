package ua.danyazero.obsession.runtime;

import ua.danyazero.obsession.api.view.ReactiveView;
import ua.danyazero.obsession.api.view.StaticView;

@FunctionalInterface
public interface Content extends ReactiveView, StaticView {
    void write() throws Exception;
}
