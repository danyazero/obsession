package ua.danyazero.obsession.spring.pages;

import ua.danyazero.obsession.api.Page;
import ua.danyazero.obsession.api.Text;
import ua.danyazero.obsession.api.component.ReactiveComponent;
import ua.danyazero.obsession.api.view.ReactiveView;

import static ua.danyazero.obsession.api.elements.ReactiveElements.div;
import static ua.danyazero.obsession.api.elements.ReactiveElements.h1;
import static ua.danyazero.obsession.api.elements.ReactiveElements.section;

@Page(path = "/unavailable", title = "Unavailable")
public class Unavailable implements ReactiveComponent {

    @Override
    public ReactiveView render() {
        return div(h1(Text.of("Tasks")), section(new Badge(), new TaskCount()));
    }
}
