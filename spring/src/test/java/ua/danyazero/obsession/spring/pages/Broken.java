package ua.danyazero.obsession.spring.pages;

import ua.danyazero.obsession.api.Page;
import ua.danyazero.obsession.api.State;
import ua.danyazero.obsession.api.Text;
import ua.danyazero.obsession.api.component.ReactiveComponent;
import ua.danyazero.obsession.api.view.ReactiveView;

import static ua.danyazero.obsession.api.elements.ReactiveElements.div;

@Page(path = "/broken", title = "Broken")
public class Broken implements ReactiveComponent {

    @State int zero;

    @Override
    public ReactiveView render() {
        return div(Text.of(1 / zero));
    }
}
