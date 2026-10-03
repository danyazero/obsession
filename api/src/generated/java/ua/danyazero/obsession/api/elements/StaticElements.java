package ua.danyazero.obsession.api.elements;

import ua.danyazero.obsession.api.attributes.*;
import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.expression.TagKind;
import ua.danyazero.obsession.api.view.StaticChild;
import ua.danyazero.obsession.api.view.StaticView;
import java.util.List;
import java.util.function.Consumer;

public class StaticElements {

	@ElementFactory(value = "div", kind = TagKind.NORMAL)
	public static StaticView div() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "div", kind = TagKind.NORMAL)
	public static StaticView div(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "div", kind = TagKind.NORMAL)
	public static StaticView div(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "div", kind = TagKind.NORMAL)
	public static StaticView div(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "div", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView div(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "div", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView div(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "p", kind = TagKind.NORMAL)
	public static StaticView p() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "p", kind = TagKind.NORMAL)
	public static StaticView p(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "p", kind = TagKind.NORMAL)
	public static StaticView p(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "p", kind = TagKind.NORMAL)
	public static StaticView p(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "p", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView p(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "p", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView p(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "br", kind = TagKind.VOID)
	public static StaticView br() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "br", kind = TagKind.VOID)
	public static StaticView br(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "br", kind = TagKind.VOID)
	public static StaticView br(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "br", kind = TagKind.VOID)
	public static StaticView br(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "br", kind = TagKind.VOID)
	public static <T extends StaticChild> StaticView br(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "br", kind = TagKind.VOID)
	public static <T extends StaticChild> StaticView br(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

}
