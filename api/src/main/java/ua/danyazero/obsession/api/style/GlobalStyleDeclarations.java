package ua.danyazero.obsession.api.style;

public final class GlobalStyleDeclarations {

    @CssGlobal
    public GlobalStyleDeclarations rule(Selector selector, Style style) {
        return this;
    }
}
