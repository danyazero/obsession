package ua.danyazero.obsession.spring.pages;

import ua.danyazero.obsession.api.State;
import ua.danyazero.obsession.api.Text;
import ua.danyazero.obsession.api.component.ReactiveComponent;
import ua.danyazero.obsession.api.view.ReactiveView;

import static ua.danyazero.obsession.api.elements.ReactiveElements.span;

public class Badge implements ReactiveComponent {

    @State int count = 2;

    @Override
    public ReactiveView render() {
        return span(Text.of(count));
    }
}
