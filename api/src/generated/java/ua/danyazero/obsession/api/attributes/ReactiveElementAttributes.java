package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.action.*;
import ua.danyazero.obsession.api.dom.HTMLElement;
import ua.danyazero.obsession.api.js.Widget;
import ua.danyazero.obsession.api.js.WidgetRef;

import java.util.function.Function;

public class ReactiveElementAttributes<T extends HTMLElement, S extends ReactiveElementAttributes<T, S>> extends Attributes<S> {

	@AttributeDetails(value = "onclick", jsValue = "click", type = AttributeType.EVENT, delegated = true)
	public S onClick(Handler handler) { return self(); }

	@AttributeDetails(value = "onclick", jsValue = "click", type = AttributeType.EVENT, delegated = true)
	public S onClick(BrowserHandler handler) { return self(); }

	@AttributeDetails(value = "onclick", jsValue = "click", type = AttributeType.EVENT, delegated = true)
	public S onClick(BrowserEventHandler<T> handler) { return self(); }

	@AttributeDetails(value = "onclick", jsValue = "click", type = AttributeType.EVENT, delegated = true)
	public <A> S onClick(UnaryHandler<A> handler) { return self(); }

	@AttributeDetails(value = "onclick", jsValue = "click", type = AttributeType.EVENT, delegated = true)
	public <A, B> S onClick(BiServerHandler<A, B> handler) { return self(); }

	@AttributeDetails(value = "onclick", jsValue = "click", type = AttributeType.EVENT, delegated = true)
	public <A, B, C> S onClick(TriServerHandler<A, B, C> handler) { return self(); }

	@AttributeDetails(value = "onkeyup", jsValue = "keyup", type = AttributeType.EVENT, delegated = true)
	public S onKeyUp(Handler handler) { return self(); }

	@AttributeDetails(value = "onkeyup", jsValue = "keyup", type = AttributeType.EVENT, delegated = true)
	public S onKeyUp(BrowserHandler handler) { return self(); }

	@AttributeDetails(value = "onkeyup", jsValue = "keyup", type = AttributeType.EVENT, delegated = true)
	public S onKeyUp(BrowserEventHandler<T> handler) { return self(); }

	@AttributeDetails(value = "onkeyup", jsValue = "keyup", type = AttributeType.EVENT, delegated = true)
	public <A> S onKeyUp(UnaryHandler<A> handler) { return self(); }

	@AttributeDetails(value = "onkeyup", jsValue = "keyup", type = AttributeType.EVENT, delegated = true)
	public <A, B> S onKeyUp(BiServerHandler<A, B> handler) { return self(); }

	@AttributeDetails(value = "onkeyup", jsValue = "keyup", type = AttributeType.EVENT, delegated = true)
	public <A, B, C> S onKeyUp(TriServerHandler<A, B, C> handler) { return self(); }

	@AttributeDetails(value = "oninput", jsValue = "input", type = AttributeType.EVENT, delegated = true)
	public S onInput(Handler handler) { return self(); }

	@AttributeDetails(value = "oninput", jsValue = "input", type = AttributeType.EVENT, delegated = true)
	public S onInput(BrowserHandler handler) { return self(); }

	@AttributeDetails(value = "oninput", jsValue = "input", type = AttributeType.EVENT, delegated = true)
	public S onInput(BrowserEventHandler<T> handler) { return self(); }

	@AttributeDetails(value = "oninput", jsValue = "input", type = AttributeType.EVENT, delegated = true)
	public <A> S onInput(UnaryHandler<A> handler) { return self(); }

	@AttributeDetails(value = "oninput", jsValue = "input", type = AttributeType.EVENT, delegated = true)
	public <A, B> S onInput(BiServerHandler<A, B> handler) { return self(); }

	@AttributeDetails(value = "oninput", jsValue = "input", type = AttributeType.EVENT, delegated = true)
	public <A, B, C> S onInput(TriServerHandler<A, B, C> handler) { return self(); }

	@AttributeDetails(value = "onchange", jsValue = "change", type = AttributeType.EVENT, delegated = true)
	public S onChange(Handler handler) { return self(); }

	@AttributeDetails(value = "onchange", jsValue = "change", type = AttributeType.EVENT, delegated = true)
	public S onChange(BrowserHandler handler) { return self(); }

	@AttributeDetails(value = "onchange", jsValue = "change", type = AttributeType.EVENT, delegated = true)
	public S onChange(BrowserEventHandler<T> handler) { return self(); }

	@AttributeDetails(value = "onchange", jsValue = "change", type = AttributeType.EVENT, delegated = true)
	public <A> S onChange(UnaryHandler<A> handler) { return self(); }

	@AttributeDetails(value = "onchange", jsValue = "change", type = AttributeType.EVENT, delegated = true)
	public <A, B> S onChange(BiServerHandler<A, B> handler) { return self(); }

	@AttributeDetails(value = "onchange", jsValue = "change", type = AttributeType.EVENT, delegated = true)
	public <A, B, C> S onChange(TriServerHandler<A, B, C> handler) { return self(); }

	@AttributeDetails(value = "onsubmit", jsValue = "submit", type = AttributeType.EVENT, delegated = true)
	public S onSubmit(Handler handler) { return self(); }

	@AttributeDetails(value = "onsubmit", jsValue = "submit", type = AttributeType.EVENT, delegated = true)
	public S onSubmit(BrowserHandler handler) { return self(); }

	@AttributeDetails(value = "onsubmit", jsValue = "submit", type = AttributeType.EVENT, delegated = true)
	public S onSubmit(BrowserEventHandler<T> handler) { return self(); }

	@AttributeDetails(value = "onsubmit", jsValue = "submit", type = AttributeType.EVENT, delegated = true)
	public <A> S onSubmit(UnaryHandler<A> handler) { return self(); }

	@AttributeDetails(value = "onsubmit", jsValue = "submit", type = AttributeType.EVENT, delegated = true)
	public <A, B> S onSubmit(BiServerHandler<A, B> handler) { return self(); }

	@AttributeDetails(value = "onsubmit", jsValue = "submit", type = AttributeType.EVENT, delegated = true)
	public <A, B, C> S onSubmit(TriServerHandler<A, B, C> handler) { return self(); }

	@AttributeDetails(value = "onfocus", jsValue = "focus", type = AttributeType.EVENT)
	public S onFocus(Handler handler) { return self(); }

	@AttributeDetails(value = "onfocus", jsValue = "focus", type = AttributeType.EVENT)
	public S onFocus(BrowserHandler handler) { return self(); }

	@AttributeDetails(value = "onfocus", jsValue = "focus", type = AttributeType.EVENT)
	public S onFocus(BrowserEventHandler<T> handler) { return self(); }

	@AttributeDetails(value = "onfocus", jsValue = "focus", type = AttributeType.EVENT)
	public <A> S onFocus(UnaryHandler<A> handler) { return self(); }

	@AttributeDetails(value = "onfocus", jsValue = "focus", type = AttributeType.EVENT)
	public <A, B> S onFocus(BiServerHandler<A, B> handler) { return self(); }

	@AttributeDetails(value = "onfocus", jsValue = "focus", type = AttributeType.EVENT)
	public <A, B, C> S onFocus(TriServerHandler<A, B, C> handler) { return self(); }

	@AttributeDetails(value = "onblur", jsValue = "blur", type = AttributeType.EVENT)
	public S onBlur(Handler handler) { return self(); }

	@AttributeDetails(value = "onblur", jsValue = "blur", type = AttributeType.EVENT)
	public S onBlur(BrowserHandler handler) { return self(); }

	@AttributeDetails(value = "onblur", jsValue = "blur", type = AttributeType.EVENT)
	public S onBlur(BrowserEventHandler<T> handler) { return self(); }

	@AttributeDetails(value = "onblur", jsValue = "blur", type = AttributeType.EVENT)
	public <A> S onBlur(UnaryHandler<A> handler) { return self(); }

	@AttributeDetails(value = "onblur", jsValue = "blur", type = AttributeType.EVENT)
	public <A, B> S onBlur(BiServerHandler<A, B> handler) { return self(); }

	@AttributeDetails(value = "onblur", jsValue = "blur", type = AttributeType.EVENT)
	public <A, B, C> S onBlur(TriServerHandler<A, B, C> handler) { return self(); }

	@AttributeDetails(value = "mount", jsValue = "mount", type = AttributeType.WIDGET)
	public S mount(Function<T, Widget> widget) { return self(); }

	@AttributeDetails(value = "mount", jsValue = "mount", type = AttributeType.WIDGET)
	public <W extends Widget> S mount(WidgetRef<W> ref, Function<T, W> widget) { return self(); }

}
