package ua.danyazero.obsession.api.style;

public final class KeyframeDeclarations {

    @CssKeyframe("from")
    public KeyframeDeclarations from(Style style) {
        return this;
    }

    @CssKeyframe("to")
    public KeyframeDeclarations to(Style style) {
        return this;
    }

    @CssKeyframe
    public KeyframeDeclarations at(int percent, Style style) {
        return this;
    }
}
