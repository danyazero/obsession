package ua.danyazero.obsession.api.elements;

import ua.danyazero.obsession.api.attributes.BaseAttributes;
import ua.danyazero.obsession.api.attributes.LinkAttributes;
import ua.danyazero.obsession.api.attributes.MetaAttributes;
import ua.danyazero.obsession.api.view.HeadChild;
import ua.danyazero.obsession.api.view.HeadView;
import ua.danyazero.obsession.blueprint.expression.TagKind;

import java.util.function.Consumer;

public class HeadElements {

    public static HeadView headOf(HeadChild... children) {
        throw new AssertException("Element factories are compiled, never executed");
    }

    @ElementFactory(value = "title", kind = TagKind.NORMAL)
    public static HeadView title(String text) {
        throw new AssertException("Element factories are compiled, never executed");
    }

    @ElementFactory(value = "meta", kind = TagKind.VOID)
    public static HeadView meta(Consumer<MetaAttributes> attribute) {
        throw new AssertException("Element factories are compiled, never executed");
    }

    @ElementFactory(value = "link", kind = TagKind.VOID)
    public static HeadView link(Consumer<LinkAttributes> attribute) {
        throw new AssertException("Element factories are compiled, never executed");
    }

    @ElementFactory(value = "base", kind = TagKind.VOID)
    public static HeadView base(Consumer<BaseAttributes> attribute) {
        throw new AssertException("Element factories are compiled, never executed");
    }
}
