package ua.danyazero.obsession.api.style;

public final class StyleDeclarations extends StyleProperties<StyleDeclarations> {

    @CssPseudo(value = ":hover", order = 70)
    public StyleDeclarations hover(Style style) {
        return this;
    }

    @CssPseudo(value = ":focus", order = 50)
    public StyleDeclarations focus(Style style) {
        return this;
    }

    @CssPseudo(value = ":focus-visible", order = 60)
    public StyleDeclarations focusVisible(Style style) {
        return this;
    }

    @CssPseudo(value = ":active", order = 80)
    public StyleDeclarations active(Style style) {
        return this;
    }

    @CssPseudo(value = ":disabled", order = 100)
    public StyleDeclarations disabled(Style style) {
        return this;
    }

    @CssPseudo(value = ":focus-within", order = 40)
    public StyleDeclarations focusWithin(Style style) {
        return this;
    }

    @CssPseudo(value = ":first-child", order = 10)
    public StyleDeclarations firstChild(Style style) {
        return this;
    }

    @CssPseudo(value = ":last-child", order = 20)
    public StyleDeclarations lastChild(Style style) {
        return this;
    }

    @CssPseudo(value = ":checked", order = 90)
    public StyleDeclarations checked(Style style) {
        return this;
    }

    @CssPseudo(value = ":visited", order = 30)
    public StyleDeclarations visited(Style style) {
        return this;
    }

    @CssPseudo(value = "::placeholder", order = 110)
    public StyleDeclarations placeholder(Style style) {
        return this;
    }

    @CssPseudo(value = "::selection", order = 120)
    public StyleDeclarations selection(Style style) {
        return this;
    }

    @CssPseudo(value = "::before", order = 130, requiresContent = true)
    public StyleDeclarations before(Style style) {
        return this;
    }

    @CssPseudo(value = "::after", order = 140, requiresContent = true)
    public StyleDeclarations after(Style style) {
        return this;
    }

    @CssGroup
    public StyleDeclarations group(Group group) {
        return this;
    }

    @CssGroupState(value = ":hover", order = 70)
    public StyleDeclarations groupHover(Group group, Style style) {
        return this;
    }

    @CssGroupState(value = ":focus-within", order = 40)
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
