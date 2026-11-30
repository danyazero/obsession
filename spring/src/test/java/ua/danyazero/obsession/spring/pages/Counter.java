package ua.danyazero.obsession.spring.pages;

import ua.danyazero.obsession.api.Page;
import ua.danyazero.obsession.api.State;
import ua.danyazero.obsession.api.Text;
import ua.danyazero.obsession.api.component.ReactiveComponent;
import ua.danyazero.obsession.api.view.ReactiveView;

import static ua.danyazero.obsession.api.elements.ReactiveElements.button;

@Page(path = "/counter", title = "Counter")
public class Counter implements ReactiveComponent {

    @State int count = 3;

    @Override
    public ReactiveView render() {
        return button(it -> it.onClick(() -> count++), Text.of("Count: " + count));
    }
}
