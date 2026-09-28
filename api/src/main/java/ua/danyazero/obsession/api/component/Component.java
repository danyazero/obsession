package ua.danyazero.obsession.api.component;


import ua.danyazero.obsession.api.view.ReactiveChild;
import ua.danyazero.obsession.api.view.StaticChild;

public sealed interface Component
        extends ReactiveChild, StaticChild
        permits ReactiveComponent, StaticComponent { }
