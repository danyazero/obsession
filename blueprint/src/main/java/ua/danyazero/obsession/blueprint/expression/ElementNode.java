package ua.danyazero.obsession.blueprint.expression;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import ua.danyazero.obsession.blueprint.Position;

public record ElementNode(
        String tag,
        TagKind kind,
        List<Attribute> attributes,
        List<EventAttribute> events,
        List<StyleVariable> styles,
        WidgetMount mount,
        List<Expression> children,
        Position position
) implements Expression {

    public ElementNode {
        attributes = List.copyOf(attributes);
        events = List.copyOf(events);
        styles = List.copyOf(styles);
        children = List.copyOf(children);
    }

    @Override
    public Set<String> reactiveRefs() {
        return Stream.concat(
                        Stream.of(attributes, events, styles, children)
                                .flatMap(List::stream),
                        Stream.ofNullable(mount)
                )
                .map(Expression::reactiveRefs)
                .flatMap(Set::stream)
                .collect(Collectors.toUnmodifiableSet());
    }

    public static Builder builder(String tag, TagKind kind, Position position) {
        return new Builder(tag, kind, position);
    }

    public static final class Builder {
        private final String tag;
        private final TagKind kind;
        private final Position position;
        private final List<Attribute> attributes = new ArrayList<>();
        private final List<EventAttribute> events = new ArrayList<>();
        private final List<StyleVariable> styles = new ArrayList<>();
        private final List<Expression> children = new ArrayList<>();
        private WidgetMount mount;

        private Builder(String tag, TagKind kind, Position position) {
            this.tag = tag;
            this.kind = kind;
            this.position = position;
        }

        public Builder addChild(Expression child) {
            children.add(child);
            return this;
        }

        public Builder addAttribute(Attribute attribute) {
            attributes.add(attribute);
            return this;
        }

        public Builder addEvent(EventAttribute event) {
            events.add(event);
            return this;
        }

        public Builder addStyle(StyleVariable style) {
            styles.add(style);
            return this;
        }

        public Builder mount(WidgetMount mount) {
            this.mount = mount;
            return this;
        }

        public ElementNode build() {
            return new ElementNode(tag, kind, attributes, events, styles, mount, children, position);
        }
    }

}
