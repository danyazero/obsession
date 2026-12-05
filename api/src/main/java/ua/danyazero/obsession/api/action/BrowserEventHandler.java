package ua.danyazero.obsession.api.action;

import ua.danyazero.obsession.api.Event;
import ua.danyazero.obsession.api.dom.HTMLElement;

@FunctionalInterface
public interface BrowserEventHandler<E extends HTMLElement> extends UnaryHandler<Event<E>> {
    @Override
    void accept(Event<E> event);
}
