package ua.danyazero.obsession.api.style;

public final class StyleDeclarations extends StyleProperties<StyleDeclarations> {

    @CssPseudo(":hover")
    public StyleDeclarations hover(Style style) {
        return this;
    }

    @CssPseudo(":focus")
    public StyleDeclarations focus(Style style) {
        return this;
    }

    @CssPseudo(":focus-visible")
    public StyleDeclarations focusVisible(Style style) {
        return this;
    }

    @CssPseudo(":active")
    public StyleDeclarations active(Style style) {
        return this;
    }

    @CssPseudo(":disabled")
    public StyleDeclarations disabled(Style style) {
        return this;
    }

    @CssPseudo(":focus-within")
    public StyleDeclarations focusWithin(Style style) {
        return this;
    }

    @CssPseudo(":first-child")
    public StyleDeclarations firstChild(Style style) {
        return this;
    }

    @CssPseudo(":last-child")
    public StyleDeclarations lastChild(Style style) {
        return this;
    }

    @CssPseudo(":checked")
    public StyleDeclarations checked(Style style) {
        return this;
    }

    @CssPseudo(":visited")
    public StyleDeclarations visited(Style style) {
        return this;
    }

    @CssPseudo("::placeholder")
    public StyleDeclarations placeholder(Style style) {
        return this;
    }

    @CssPseudo("::selection")
    public StyleDeclarations selection(Style style) {
        return this;
    }

    @CssPseudo(value = "::before", requiresContent = true)
    public StyleDeclarations before(Style style) {
        return this;
    }

    @CssPseudo(value = "::after", requiresContent = true)
    public StyleDeclarations after(Style style) {
        return this;
    }

    @CssGroup
    public StyleDeclarations group(Group group) {
        return this;
    }

    @CssGroupState(":hover")
    public StyleDeclarations groupHover(Group group, Style style) {
        return this;
    }

    @CssGroupState(":focus-within")
    public StyleDeclarations groupFocusWithin(Group group, Style style) {
        return this;
    }

    @CssInclude
    public StyleDeclarations include(Style... styles) {
        return this;
    }

    @CssCondition
    public StyleDeclarations when(boolean condition, Style then) {
        return this;
    }

    @CssCondition
    public StyleDeclarations when(boolean condition, Style then, Style otherwise) {
        return this;
    }

    @CssMatch
    public <E extends Enum<E>> StyleDeclarations match(E value, Match<E> cases) {
        return this;
    }

    @CssCustom
    public StyleDeclarations custom(String property, String value) {
        return this;
    }
}
