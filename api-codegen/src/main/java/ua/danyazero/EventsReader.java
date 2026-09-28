package ua.danyazero;

import tools.jackson.core.type.TypeReference;

import java.util.List;

class EventsReader extends Reader<List<EventsReader.Event>> {

    @Override
    String resourceName() {
        return "events.yaml";
    }

    @Override
    TypeReference<List<Event>> typeReference() {
        return new TypeReference<>() {};
    }

    public record Event(
            String method,
            String html,
            String js
    ) { }

}
