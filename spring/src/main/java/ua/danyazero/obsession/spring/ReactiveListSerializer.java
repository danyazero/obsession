package ua.danyazero.obsession.spring;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import ua.danyazero.obsession.api.list.ReactiveList;

final class ReactiveListSerializer extends ValueSerializer<ReactiveList<?>> {

    @Override
    public Class<?> handledType() {
        return ReactiveList.class;
    }

    @Override
    public void serialize(ReactiveList<?> value, JsonGenerator out, SerializationContext ctx) throws JacksonException {
        ctx.writeValue(out, value.toList());
    }
}
