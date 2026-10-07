package ua.danyazero.obsession.analyzer;

public sealed interface ParameterBinding {

	ParameterBinding SERVER_ONLY = new ServerOnly();

	public record Prop(String field) implements ParameterBinding { }
	
	public record StateSeed(String field) implements ParameterBinding { }
	
	public record ServerOnly() implements ParameterBinding { }
	
}