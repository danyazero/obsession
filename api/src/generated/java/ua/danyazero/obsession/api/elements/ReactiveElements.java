package ua.danyazero.obsession.api.elements;

import ua.danyazero.obsession.api.attributes.*;
import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.blueprint.expression.TagKind;
import ua.danyazero.obsession.api.view.ReactiveChild;
import ua.danyazero.obsession.api.view.ReactiveView;
import java.util.List;
import java.util.function.Consumer;

public class ReactiveElements {

	@ElementFactory(value = "div", kind = TagKind.NORMAL)
	public static ReactiveView div() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "div", kind = TagKind.NORMAL)
	public static ReactiveView div(Consumer<ReactiveAttributes<HTMLElement>> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "div", kind = TagKind.NORMAL)
	public static ReactiveView div(Consumer<ReactiveAttributes<HTMLElement>> attribute, ReactiveChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "div", kind = TagKind.NORMAL)
	public static ReactiveView div(ReactiveChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "div", kind = TagKind.NORMAL)
	public static <T extends ReactiveChild> ReactiveView div(Consumer<ReactiveAttributes<HTMLElement>> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "div", kind = TagKind.NORMAL)
	public static <T extends ReactiveChild> ReactiveView div(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "p", kind = TagKind.NORMAL)
	public static ReactiveView p() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "p", kind = TagKind.NORMAL)
	public static ReactiveView p(Consumer<ReactiveAttributes<HTMLElement>> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "p", kind = TagKind.NORMAL)
	public static ReactiveView p(Consumer<ReactiveAttributes<HTMLElement>> attribute, ReactiveChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "p", kind = TagKind.NORMAL)
	public static ReactiveView p(ReactiveChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "p", kind = TagKind.NORMAL)
	public static <T extends ReactiveChild> ReactiveView p(Consumer<ReactiveAttributes<HTMLElement>> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "p", kind = TagKind.NORMAL)
	public static <T extends ReactiveChild> ReactiveView p(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "br", kind = TagKind.VOID)
	public static ReactiveView br() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "br", kind = TagKind.VOID)
	public static ReactiveView br(Consumer<ReactiveAttributes<HTMLElement>> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "br", kind = TagKind.VOID)
	public static ReactiveView br(Consumer<ReactiveAttributes<HTMLElement>> attribute, ReactiveChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "br", kind = TagKind.VOID)
	public static ReactiveView br(ReactiveChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "br", kind = TagKind.VOID)
	public static <T extends ReactiveChild> ReactiveView br(Consumer<ReactiveAttributes<HTMLElement>> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "br", kind = TagKind.VOID)
	public static <T extends ReactiveChild> ReactiveView br(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "a", kind = TagKind.NORMAL)
	public static ReactiveView a() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "a", kind = TagKind.NORMAL)
	public static ReactiveView a(Consumer<ReactiveAnchorAttributes<HTMLElement>> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "a", kind = TagKind.NORMAL)
	public static ReactiveView a(Consumer<ReactiveAnchorAttributes<HTMLElement>> attribute, ReactiveChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "a", kind = TagKind.NORMAL)
	public static ReactiveView a(ReactiveChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "a", kind = TagKind.NORMAL)
	public static <T extends ReactiveChild> ReactiveView a(Consumer<ReactiveAnchorAttributes<HTMLElement>> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "a", kind = TagKind.NORMAL)
	public static <T extends ReactiveChild> ReactiveView a(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

}
