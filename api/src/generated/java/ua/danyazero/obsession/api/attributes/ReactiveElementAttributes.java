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

	@AttributeDetails(value = "mount", jsValue = "mount", type = AttributeType.WIDGET)
	public S mount(Function<T, Widget> widget) { return self(); }

	@AttributeDetails(value = "mount", jsValue = "mount", type = AttributeType.WIDGET)
	public <W extends Widget> S mount(WidgetRef<W> ref, Function<T, W> widget) { return self(); }

}
