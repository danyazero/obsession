package ua.danyazero.obsession.api.attributes;

import ua.danyazero.obsession.api.action.*;
import ua.danyazero.obsession.api.dom.HTMLElement;

public class ReactiveElementAttributes<T extends HTMLElement, S extends ReactiveElementAttributes<T, S>> extends Attributes<S> {

	@AttributeDetails(value = "onclick", jsValue = "click, delegated = true", type = AttributeType.EVENT)
	public S onClick(Handler handler) { return self(); }

	@AttributeDetails(value = "onclick", jsValue = "click, delegated = true", type = AttributeType.EVENT)
	public S onClick(BrowserHandler handler) { return self(); }

	@AttributeDetails(value = "onclick", jsValue = "click, delegated = true", type = AttributeType.EVENT)
	public <A> S onClick(ServerHandler<A> handler) { return self(); }

	@AttributeDetails(value = "onclick", jsValue = "click, delegated = true", type = AttributeType.EVENT)
	public <A, B> S onClick(BiServerHandler<A, B> handler) { return self(); }

	@AttributeDetails(value = "onclick", jsValue = "click, delegated = true", type = AttributeType.EVENT)
	public <A, B, C> S onClick(TriServerHandler<A, B, C> handler) { return self(); }

	@AttributeDetails(value = "onkeyup", jsValue = "keyup, delegated = true", type = AttributeType.EVENT)
	public S onKeyUp(Handler handler) { return self(); }

	@AttributeDetails(value = "onkeyup", jsValue = "keyup, delegated = true", type = AttributeType.EVENT)
	public S onKeyUp(BrowserHandler handler) { return self(); }

	@AttributeDetails(value = "onkeyup", jsValue = "keyup, delegated = true", type = AttributeType.EVENT)
	public <A> S onKeyUp(ServerHandler<A> handler) { return self(); }

	@AttributeDetails(value = "onkeyup", jsValue = "keyup, delegated = true", type = AttributeType.EVENT)
	public <A, B> S onKeyUp(BiServerHandler<A, B> handler) { return self(); }

	@AttributeDetails(value = "onkeyup", jsValue = "keyup, delegated = true", type = AttributeType.EVENT)
	public <A, B, C> S onKeyUp(TriServerHandler<A, B, C> handler) { return self(); }

}
