package ua.danyazero.obsession.api.elements;

import ua.danyazero.obsession.api.attributes.*;
import ua.danyazero.obsession.api.dom.*;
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

	@ElementFactory(value = "a", kind = TagKind.NORMAL)
	public static StaticView a() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "a", kind = TagKind.NORMAL)
	public static StaticView a(Consumer<AnchorAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "a", kind = TagKind.NORMAL)
	public static StaticView a(Consumer<AnchorAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "a", kind = TagKind.NORMAL)
	public static StaticView a(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "a", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView a(Consumer<AnchorAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "a", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView a(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "span", kind = TagKind.NORMAL)
	public static StaticView span() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "span", kind = TagKind.NORMAL)
	public static StaticView span(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "span", kind = TagKind.NORMAL)
	public static StaticView span(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "span", kind = TagKind.NORMAL)
	public static StaticView span(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "span", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView span(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "span", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView span(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h1", kind = TagKind.NORMAL)
	public static StaticView h1() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h1", kind = TagKind.NORMAL)
	public static StaticView h1(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h1", kind = TagKind.NORMAL)
	public static StaticView h1(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h1", kind = TagKind.NORMAL)
	public static StaticView h1(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h1", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView h1(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h1", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView h1(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h2", kind = TagKind.NORMAL)
	public static StaticView h2() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h2", kind = TagKind.NORMAL)
	public static StaticView h2(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h2", kind = TagKind.NORMAL)
	public static StaticView h2(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h2", kind = TagKind.NORMAL)
	public static StaticView h2(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h2", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView h2(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h2", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView h2(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h3", kind = TagKind.NORMAL)
	public static StaticView h3() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h3", kind = TagKind.NORMAL)
	public static StaticView h3(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h3", kind = TagKind.NORMAL)
	public static StaticView h3(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h3", kind = TagKind.NORMAL)
	public static StaticView h3(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h3", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView h3(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h3", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView h3(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h4", kind = TagKind.NORMAL)
	public static StaticView h4() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h4", kind = TagKind.NORMAL)
	public static StaticView h4(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h4", kind = TagKind.NORMAL)
	public static StaticView h4(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h4", kind = TagKind.NORMAL)
	public static StaticView h4(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h4", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView h4(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h4", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView h4(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h5", kind = TagKind.NORMAL)
	public static StaticView h5() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h5", kind = TagKind.NORMAL)
	public static StaticView h5(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h5", kind = TagKind.NORMAL)
	public static StaticView h5(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h5", kind = TagKind.NORMAL)
	public static StaticView h5(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h5", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView h5(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h5", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView h5(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h6", kind = TagKind.NORMAL)
	public static StaticView h6() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h6", kind = TagKind.NORMAL)
	public static StaticView h6(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h6", kind = TagKind.NORMAL)
	public static StaticView h6(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h6", kind = TagKind.NORMAL)
	public static StaticView h6(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h6", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView h6(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "h6", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView h6(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "ul", kind = TagKind.NORMAL)
	public static StaticView ul() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "ul", kind = TagKind.NORMAL)
	public static StaticView ul(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "ul", kind = TagKind.NORMAL)
	public static StaticView ul(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "ul", kind = TagKind.NORMAL)
	public static StaticView ul(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "ul", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView ul(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "ul", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView ul(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "ol", kind = TagKind.NORMAL)
	public static StaticView ol() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "ol", kind = TagKind.NORMAL)
	public static StaticView ol(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "ol", kind = TagKind.NORMAL)
	public static StaticView ol(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "ol", kind = TagKind.NORMAL)
	public static StaticView ol(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "ol", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView ol(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "ol", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView ol(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "li", kind = TagKind.NORMAL)
	public static StaticView li() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "li", kind = TagKind.NORMAL)
	public static StaticView li(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "li", kind = TagKind.NORMAL)
	public static StaticView li(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "li", kind = TagKind.NORMAL)
	public static StaticView li(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "li", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView li(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "li", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView li(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "section", kind = TagKind.NORMAL)
	public static StaticView section() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "section", kind = TagKind.NORMAL)
	public static StaticView section(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "section", kind = TagKind.NORMAL)
	public static StaticView section(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "section", kind = TagKind.NORMAL)
	public static StaticView section(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "section", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView section(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "section", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView section(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "header", kind = TagKind.NORMAL)
	public static StaticView header() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "header", kind = TagKind.NORMAL)
	public static StaticView header(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "header", kind = TagKind.NORMAL)
	public static StaticView header(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "header", kind = TagKind.NORMAL)
	public static StaticView header(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "header", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView header(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "header", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView header(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "footer", kind = TagKind.NORMAL)
	public static StaticView footer() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "footer", kind = TagKind.NORMAL)
	public static StaticView footer(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "footer", kind = TagKind.NORMAL)
	public static StaticView footer(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "footer", kind = TagKind.NORMAL)
	public static StaticView footer(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "footer", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView footer(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "footer", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView footer(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "main", kind = TagKind.NORMAL)
	public static StaticView main() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "main", kind = TagKind.NORMAL)
	public static StaticView main(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "main", kind = TagKind.NORMAL)
	public static StaticView main(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "main", kind = TagKind.NORMAL)
	public static StaticView main(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "main", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView main(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "main", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView main(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "nav", kind = TagKind.NORMAL)
	public static StaticView nav() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "nav", kind = TagKind.NORMAL)
	public static StaticView nav(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "nav", kind = TagKind.NORMAL)
	public static StaticView nav(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "nav", kind = TagKind.NORMAL)
	public static StaticView nav(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "nav", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView nav(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "nav", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView nav(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "article", kind = TagKind.NORMAL)
	public static StaticView article() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "article", kind = TagKind.NORMAL)
	public static StaticView article(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "article", kind = TagKind.NORMAL)
	public static StaticView article(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "article", kind = TagKind.NORMAL)
	public static StaticView article(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "article", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView article(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "article", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView article(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "aside", kind = TagKind.NORMAL)
	public static StaticView aside() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "aside", kind = TagKind.NORMAL)
	public static StaticView aside(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "aside", kind = TagKind.NORMAL)
	public static StaticView aside(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "aside", kind = TagKind.NORMAL)
	public static StaticView aside(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "aside", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView aside(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "aside", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView aside(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "strong", kind = TagKind.NORMAL)
	public static StaticView strong() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "strong", kind = TagKind.NORMAL)
	public static StaticView strong(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "strong", kind = TagKind.NORMAL)
	public static StaticView strong(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "strong", kind = TagKind.NORMAL)
	public static StaticView strong(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "strong", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView strong(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "strong", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView strong(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "em", kind = TagKind.NORMAL)
	public static StaticView em() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "em", kind = TagKind.NORMAL)
	public static StaticView em(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "em", kind = TagKind.NORMAL)
	public static StaticView em(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "em", kind = TagKind.NORMAL)
	public static StaticView em(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "em", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView em(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "em", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView em(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "small", kind = TagKind.NORMAL)
	public static StaticView small() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "small", kind = TagKind.NORMAL)
	public static StaticView small(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "small", kind = TagKind.NORMAL)
	public static StaticView small(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "small", kind = TagKind.NORMAL)
	public static StaticView small(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "small", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView small(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "small", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView small(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "code", kind = TagKind.NORMAL)
	public static StaticView code() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "code", kind = TagKind.NORMAL)
	public static StaticView code(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "code", kind = TagKind.NORMAL)
	public static StaticView code(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "code", kind = TagKind.NORMAL)
	public static StaticView code(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "code", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView code(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "code", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView code(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "pre", kind = TagKind.NORMAL)
	public static StaticView pre() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "pre", kind = TagKind.NORMAL)
	public static StaticView pre(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "pre", kind = TagKind.NORMAL)
	public static StaticView pre(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "pre", kind = TagKind.NORMAL)
	public static StaticView pre(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "pre", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView pre(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "pre", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView pre(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "hr", kind = TagKind.VOID)
	public static StaticView hr() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "hr", kind = TagKind.VOID)
	public static StaticView hr(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "img", kind = TagKind.VOID)
	public static StaticView img() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "img", kind = TagKind.VOID)
	public static StaticView img(Consumer<ImageAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "label", kind = TagKind.NORMAL)
	public static StaticView label() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "label", kind = TagKind.NORMAL)
	public static StaticView label(Consumer<LabelAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "label", kind = TagKind.NORMAL)
	public static StaticView label(Consumer<LabelAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "label", kind = TagKind.NORMAL)
	public static StaticView label(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "label", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView label(Consumer<LabelAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "label", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView label(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "input", kind = TagKind.VOID)
	public static StaticView input() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "input", kind = TagKind.VOID)
	public static StaticView input(Consumer<InputAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "button", kind = TagKind.NORMAL)
	public static StaticView button() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "button", kind = TagKind.NORMAL)
	public static StaticView button(Consumer<ButtonAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "button", kind = TagKind.NORMAL)
	public static StaticView button(Consumer<ButtonAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "button", kind = TagKind.NORMAL)
	public static StaticView button(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "button", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView button(Consumer<ButtonAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "button", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView button(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "form", kind = TagKind.NORMAL)
	public static StaticView form() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "form", kind = TagKind.NORMAL)
	public static StaticView form(Consumer<FormAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "form", kind = TagKind.NORMAL)
	public static StaticView form(Consumer<FormAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "form", kind = TagKind.NORMAL)
	public static StaticView form(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "form", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView form(Consumer<FormAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "form", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView form(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "fieldset", kind = TagKind.NORMAL)
	public static StaticView fieldset() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "fieldset", kind = TagKind.NORMAL)
	public static StaticView fieldset(Consumer<FieldsetAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "fieldset", kind = TagKind.NORMAL)
	public static StaticView fieldset(Consumer<FieldsetAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "fieldset", kind = TagKind.NORMAL)
	public static StaticView fieldset(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "fieldset", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView fieldset(Consumer<FieldsetAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "fieldset", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView fieldset(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "legend", kind = TagKind.NORMAL)
	public static StaticView legend() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "legend", kind = TagKind.NORMAL)
	public static StaticView legend(Consumer<StaticAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "legend", kind = TagKind.NORMAL)
	public static StaticView legend(Consumer<StaticAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "legend", kind = TagKind.NORMAL)
	public static StaticView legend(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "legend", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView legend(Consumer<StaticAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "legend", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView legend(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "select", kind = TagKind.NORMAL)
	public static StaticView select() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "select", kind = TagKind.NORMAL)
	public static StaticView select(Consumer<SelectAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "select", kind = TagKind.NORMAL)
	public static StaticView select(Consumer<SelectAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "select", kind = TagKind.NORMAL)
	public static StaticView select(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "select", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView select(Consumer<SelectAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "select", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView select(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "option", kind = TagKind.NORMAL)
	public static StaticView option() {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "option", kind = TagKind.NORMAL)
	public static StaticView option(Consumer<OptionAttributes> attribute) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "option", kind = TagKind.NORMAL)
	public static StaticView option(Consumer<OptionAttributes> attribute, StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "option", kind = TagKind.NORMAL)
	public static StaticView option(StaticChild... children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "option", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView option(Consumer<OptionAttributes> attribute, List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

	@ElementFactory(value = "option", kind = TagKind.NORMAL)
	public static <T extends StaticChild> StaticView option(List<T> children) {
		throw new AssertException("Element factories are compiled, never executed");
	}

}
