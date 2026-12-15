package ua.danyazero.obsession.spring;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.BeanProperty;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ValueDeserializer;
import ua.danyazero.obsession.api.list.ReactiveList;

import java.util.List;

final class ReactiveListDeserializer extends ValueDeserializer<ReactiveList<?>> {

    private final JavaType items;

    ReactiveListDeserializer() {
        this(null);
    }

    private ReactiveListDeserializer(JavaType items) {
        this.items = items;
    }

    @Override
    public ValueDeserializer<?> createContextual(DeserializationContext ctx, BeanProperty property) {
        var item = ctx.getContextualType().containedTypeOrUnknown(0);

        return new ReactiveListDeserializer(ctx.getTypeFactory().constructCollectionType(List.class, item));
    }

    @Override
    public ReactiveList<?> deserialize(JsonParser in, DeserializationContext ctx) {
        if (items == null) {
            throw new IllegalStateException("The deserializer of a reactive list has no item type");
        }
        List<?> list = ctx.readValue(in, items);

        return ReactiveList.copyOf(list);
    }
}
