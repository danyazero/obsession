package ua.danyazero.obsession.api.component;


import ua.danyazero.obsession.api.view.ReactiveView;

public non-sealed interface ReactiveComponent extends Component {
    ReactiveView render();
}
