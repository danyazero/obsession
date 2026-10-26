package ua.danyazero.obsession.blueprint.codec;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.jsontype.TypeSerializer;
import tools.jackson.databind.ser.std.StdSerializer;
import ua.danyazero.obsession.blueprint.expression.ErrorExpression;

final class RefuseErrors extends StdSerializer<ErrorExpression> {

    RefuseErrors() {
        super(ErrorExpression.class);
    }

	@Override
	public void serialize(ErrorExpression value, JsonGenerator gen, SerializationContext ctx) throws JacksonException {
    	throw new IllegalStateException("ErrorExpression must never reach the codec: a unit with errors is not saved");
	}

	@Override
	public void serializeWithType(ErrorExpression value, JsonGenerator gen, SerializationContext ctx, TypeSerializer typeSerializer) {
	    serialize(value, gen, ctx);
	}

	
}