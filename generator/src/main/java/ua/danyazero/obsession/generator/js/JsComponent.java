package ua.danyazero.obsession.generator.js;

import ua.danyazero.obsession.blueprint.expression.CallbackReference;
import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.ComponentMethodCall;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;
import ua.danyazero.obsession.blueprint.expression.WidgetMount;
import ua.danyazero.obsession.generator.names.JsNames;
import ua.danyazero.obsession.generator.names.UnitName;
import ua.danyazero.obsession.plan.*;

import java.util.*;
import java.util.stream.Collectors;

public class JsComponent {

    private final Imports imports;
    private final JsExpressions expressions;
    private final Map<String, String> hashes;
    private final Map<String, ComponentBlueprint> components;
    private final SortedSet<String> delegated = new TreeSet<>();

    public JsComponent(Imports imports, Map<String, String> hashes, Map<String, ComponentBlueprint> components) {
        this.hashes = hashes;
        this.components = components;
        this.imports = imports;
        this.expressions = new JsExpressions(imports);
    }

    public void descriptor(JsWriter js, ComponentBlueprint component, UnitName name, UnitPlan unit, boolean created) {
        var parts = UnitParts.of(unit);
        var tail = "";
        if (created) {
            js.line("const " + name.template() + " = " + JsTemplate.print(unit, hashes, imports) + ";");
            tail = ", " + name.template();
        }
        if (created && unit.kind() == UnitKind.COMPONENT && !component.state().isEmpty()) {
            var values = new StringJoiner(", ", (component.constants().isEmpty() ? "(z)" : "(z, u)") + " => ({ ", ", ...z })");
            for (var field : component.state()) {
                values.add(field.name() + ": " + expressions.value(field.value()));
            }
            tail += ", " + values;
        }

        js.line("const " + name.descriptor() + " = " + imports.runtime(RuntimeName.DESCRIPTOR)
                + "(" + parts.elements().size() + ", " + JsWriter.string(parts.children()) + tail + ");");
    }

    public void function(JsWriter js, ComponentBlueprint component, UnitName name, UnitPlan unit) {
        if (unit.kind() != UnitKind.COMPONENT) {
            throw new IllegalArgumentException("A component function prints the unit of a component, but the unit of " + unit.owner() + " is " + unit.kind());
        }
        if (!unit.owner().equals(component.qualifiedName())) {
            throw new IllegalArgumentException("The plan of " + unit.owner() + " is not the plan of " + component.qualifiedName());
        }

        var locals = Locals.of(unit);
        var parts = UnitParts.of(unit);
        var head = "const " + name.function() + " = (u, p, s) => {";
        if (component.state().isEmpty() && component.queries().isEmpty() && parts.isEmpty()) {
            js.line(head + "};");
            return;
        }

        js.open(head);
        for (var field : component.state()) {
            state(js, field);
        }
        var used = UnitExpressions.of(unit, component.queries());
        methods(js, used);
        var statuses = HandlerStatuses.of(used);
        if (ServerRuns.has(unit) || !statuses.isEmpty()) {
            js.line("const queue = u.queue();");
        }
        for (var handler : statuses) {
            js.line("const " + JsNames.status(handler) + " = queue.status(" + JsWriter.string(handler) + ");");
        }
        for (var query : component.queries()) {
            query(js, component, query);
        }
        for (var widget : component.widgets()) {
            js.line("const " + JsNames.widget(widget) + " = u.widget();");
        }
        locals(js, unit);
        elements(js, parts, null, locals);
        boundaries(js, name, parts, locals);
        js.close("};");
    }

    private void methods(JsWriter js, List<Expression> used) {
        var written = new HashSet<String>();
        for (var expression : used) {
            if (expression instanceof ComponentMethodCall call && written.add(call.name())) {
                expressions.method(js, call);
            }
        }
    }

    public void functions(JsWriter js) {
        expressions.functions(js);
    }

    public List<String> delegatedEvents() {
        return List.copyOf(delegated);
    }

    private void elements(JsWriter js, UnitParts parts, String item, Locals locals) {
        for (var element : parts.elements()) {
            js.line("const " + element(element) + " = u.el[" + element.address().value() + "];");
        }
        for (var element : parts.elements()) {
            events(js, element);
        }
        var patch = new ArrayList<Binding>();
        for (var element : parts.elements()) {
            for (var binding : bindings(element)) {
                switch (mode(binding.value(), item, locals)) {
                    case DIRECT -> js.line(binding.invocation(imports, expressions) + ";");
                    case EFFECT -> js.line("u.effect(() => " + binding.invocation(imports, expressions) + ");");
                    case ITEM_PATCH -> patch.add(binding);
                }
            }
        }
        patch(js, patch);
        for (var element : parts.elements()) {
            if (element.mount() != null) {
                mount(js, element, element.mount());
            }
        }
    }

    private void mount(JsWriter js, BoundElement element, WidgetMount mount) {
        js.write("u.mount(" + element(element) + ", " + imports.function(mount.function()) + ", () => ");
        expressions.array(js, mount.arguments());
        js.line((mount.widget() == null ? "" : ", " + JsNames.widget(mount.widget())) + ");");
    }

    private void boundaries(JsWriter js, UnitName name, UnitParts parts, Locals locals) {
        for (var boundary : parts.boundaries()) {
            switch (boundary) {
                case BoundaryText text ->
                        js.line("u.text(" + text.id().value() + ", () => " + expressions.arrowBody(text.value()) + ");");
                case ComponentPlan child -> component(js, name, child, locals);
                case ShowPlan show -> show(js, name, show, locals);
                case ListPlan list -> list(js, name, list, locals);
                default ->
                        throw new IllegalArgumentException("The component function cannot print the boundary " + boundary);
            }
        }
        for (var slot : parts.slots()) {
            js.line("u.slot(" + slot.id() + ", p." + slot.name() + ");");
        }
    }

    private void locals(JsWriter js, UnitPlan unit) {
        for (var local : unit.locals()) {
            local(js, local);
        }
    }

    private void list(JsWriter js, UnitName name, ListPlan list, Locals locals) {
        var row = name.row(list.id());
        var item = JsNames.local(list.itemName());
        var descriptor = row.descriptor();
        var position = list.tracksPosition();
        var seeds = "undefined";
        if (list.row().roots().getFirst() instanceof RowComponent component) {
            descriptor = rowComponent(js, row, list, locals);
            seeds = rowSeeds(component, item);
            position = true;
        } else {
            var parts = UnitParts.of(list.row());
            var head = "const " + row.function() + " = (u, " + item + ") => {";
            if (parts.isEmpty()) {
                js.line(head + "};");
            } else {
                js.open(head);
                locals(js, list.row());
                elements(js, parts, list.itemName(), locals);
                boundaries(js, row, parts, locals);
                js.close("};");
            }
        }

        js.line("u.list(" + list.id().value() + ", " + descriptor + ", " + row.function()
                + ", () => " + expressions.lists().source(list.source())
                + ", (" + item + ") => " + item + switch (list.key()) {
                    case ListKey.Field(var field) -> "." + field;
                    case ListKey.Item ignored -> "";
                }
                + (position ? ", " + seeds + ", true" : "") + ");"
        );
    }

    private String rowComponent(JsWriter js, UnitName row, ListPlan list, Locals locals) {
        if (!list.row().locals().isEmpty()) {
            throw new IllegalArgumentException("A row that is a component cannot declare local variables, but the row of " + list.row().owner() + " declares " + list.row().locals());
        }
        if (!(list.row().roots().getFirst() instanceof RowComponent(var name, var arguments))) {
            throw new IllegalArgumentException("The row of " + list.row().owner() + " is not a component");
        }
        var item = JsNames.local(list.itemName());
        var props = new ArrayList<Map.Entry<String, Expression>>();
        var contents = new ArrayList<ContentPlan>();
        for (var argument : arguments) {
            switch (argument) {
                case ValueArgument value -> {
                    for (var to : value.targets()) {
                        switch (to) {
                            case Target.Prop(var field) -> props.add(Map.entry(field, value.value()));
                            case Target.Bound(var field) -> throw new IllegalArgumentException("The row of " + name + " gets a place for the bound field '" + field + "', but an item of a list is not a place");
                            default -> { }
                        }
                    }
                }
                case ViewArgument view -> contents.addAll(view.contents());
            }
        }

        addUnset(name, props);

        var target = UnitName.of(hashOf(name));
        var head = "const " + row.function() + " = (u, " + item + ", s) => ";
        var call = target.function() + "(u, {";
        if (props.isEmpty() && contents.isEmpty()) {
            js.line(head + call + "}, s);");
            return target.descriptor();
        }
        if (!contents.isEmpty()) {
            js.open(head + "{");
        }
        var given = contents.stream()
                .map(it -> it.slot() + ": u.row." + content(js, row, it, locals) + ",")
                .toList();
        js.open(!contents.isEmpty() ? call : head + call);
        for (var prop : props) {
            prop(js, name, prop.getKey(), prop.getValue());
        }
        given.forEach(js::line);
        js.close("}, s);");
        if (!contents.isEmpty()) {
            js.close("};");
        }

        return target.descriptor();
    }

    private String rowSeeds(RowComponent component, String item) {
        var seeds = new ArrayList<String>();
        for (var argument : component.arguments()) {
            if (!(argument instanceof ValueArgument value)) continue;

            for (var to : value.targets()) {
                if (to instanceof Target.StateSeed(var field)) {
                    seeds.add(field + ": " + expressions.value(value.value()));
                }
            }
        }

        return seeds.isEmpty() ? "undefined" : "(" + item + ") => ({ " + String.join(", ", seeds) + " })";
    }

    private void show(JsWriter js, UnitName name, ShowPlan show, Locals locals) {
        var whenTrue = branch(js, name.whenTrue(show.id()), show.whenTrue(), locals);
        var whenFalse = branch(js, name.whenFalse(show.id()), show.whenFalse(), locals);

        js.line("u.show(" + show.id().value() + ", () => " + expressions.arrowBody(show.condition()) + ", " + whenTrue + ", " + whenFalse + ");");
    }

    private String branch(JsWriter js, UnitName name, UnitPlan branch, Locals locals) {
        if (branch.roots().isEmpty()) return "null, null";

        closure(js, name, branch, locals);
        return name.descriptor() + ", " + name.function();
    }

    private void closure(JsWriter js, UnitName name, UnitPlan unit, Locals locals) {
        var parts = UnitParts.of(unit);
        var head = "const " + name.function() + " = (u) => {";
        if (parts.isEmpty()) {
            js.line(head + "};");
        } else {
            js.open(head);
            locals(js, unit);
            elements(js, parts, null, locals);
            boundaries(js, name, parts, locals);
            js.close("};");
        }
    }

    private void component(JsWriter js, UnitName owner, ComponentPlan child, Locals locals) {
        var name = UnitName.of(hashOf(child.qualifiedName()));
        var head = "u.component(" + child.id().value() + ", " + name.descriptor() + ", " + name.function();

        var props = new ArrayList<Map.Entry<String, Expression>>();
        var contents = new ArrayList<String>();
        var seeds = new ArrayList<String>();
        var places = new ArrayList<String>();

        for (var argument : child.arguments()) {
            switch (argument) {
                case ValueArgument value -> {
                    for (var target : value.targets()) {
                        switch (target) {
                            case Target.StateSeed(var field) ->
                                    seeds.add(field + ": " + expressions.value(value.value()));
                            case Target.Prop(var field) -> props.add(Map.entry(field, value.value()));
                            case Target.Bound(var field) -> places.add(field + ": " + expressions.signal(value.value()) + ",");
                        }
                    }
                }
                case ViewArgument view -> {
                    for (var content : view.contents()) {
                        contents.add(content.slot() + ": u." + content(js, owner, content, locals) + ",");
                    }
                }
            }
        }
        addUnset(child.qualifiedName(), props);
        var hasProps = !props.isEmpty() || !places.isEmpty() || !contents.isEmpty();

        var tail = seeds.isEmpty() ? ");" : ", { " + String.join(", ", seeds) + " });";
        if (!hasProps) {
            js.line(head + (seeds.isEmpty() ? "" : ", {}") + tail);
            return;
        }

        js.open(head + ", {");
        for (var prop : props) {
            prop(js, child.qualifiedName(), prop.getKey(), prop.getValue());
        }
        places.forEach(js::line);
        for (
                var content : contents) {
            js.line(content);
        }
        js.close("}" + tail);
    }

    private String content(JsWriter js, UnitName owner, ContentPlan content, Locals locals) {
        var id = content.id().value();

        return switch (content) {
            case TextContent text -> "textContent(" + id + ", () => " + expressions.arrowBody(text.value()) + ")";
            case FragmentContent fragment -> {
                var name = owner.slot(content.id());
                closure(js, name, fragment.unit(), locals);
                yield "content(" + id + ", " + name.descriptor() + ", " + name.function() + ")";
            }
        };
    }

    private void patch(JsWriter js, List<Binding> bindings) {
        if (bindings.isEmpty()) return;

        if (bindings.size() == 1) {
            var binding = bindings.getFirst();
            js.line("u.effect(() => " + binding.invocation(imports, expressions) + ");");
            return;
        }

        js.open("u.effect(() => {");
        for (var binding : bindings) {
            js.line(binding.invocation(imports, expressions) + ";");
        }
        js.close("});");
    }

    private void prop(JsWriter js, String component, String name, Expression value) {
        switch (value) {
            case HandlerExpression handler -> handler(js, name + ": ", handler, ",");
            case VariableExpression variable
                    when variable.kind() == VariableKind.PROP ->
                    js.line(name + ": " + expressions.value(variable) + ",");
            case CallbackReference reference -> js.line(name + ": " + expressions.value(reference) + ",");
            case LiteralExpression literal when isCallback(component, name) ->
                    js.line(name + ": " + expressions.value(literal) + ",");
            default -> js.line(name + ": () => " + expressions.arrowBody(value) + ",");
        }
    }

    private void local(JsWriter js, LocalPlan local) {
        var value = local.type().isReactiveList() ? expressions.lists().source(local.value()) : expressions.arrowBody(local.value());

        js.line("const " + JsNames.local(local.name()) + " = u.computed(() => " + value + ");");
    }

    private void state(JsWriter js, StateField field) {

        var first = "s." + field.name();
        var signal = field.type().isReactiveList()
                ? "u.listState(" + first + ")"
                : imports.runtime(RuntimeName.SIGNAL) + "(" + first + ")";

        js.line("const " + JsNames.state(field.name()) + " = " + signal + ";");
    }

    private void query(JsWriter js, ComponentBlueprint component, QueryField query) {
        var options = new StringJoiner(", ", ", { ", " }").setEmptyValue("");
        if (query.type().isReactiveList()) options.add("list: true");
        if (query.debounceMillis() > 0) options.add("debounce: " + query.debounceMillis());
        if (query.enabled() != null) options.add("enabled: () => " + expressions.arrowBody(query.enabled()));

        js.line("const " + JsNames.query(query.name()) + " = u.query(" + JsWriter.string(query.name()) + ", "
                + JsWriter.string(hashOf(component.qualifiedName())) + ", " + JsWriter.string(query.action()) + ", "
                + expressions.inputs(query.arguments()) + options + ");");
    }

    private void events(JsWriter js, BoundElement element) {
        for (int i = 0; i < element.events().size(); i++) {
            var event = element.events().get(i);
            if (event.delegated()) {
                delegated.add(event.jsName());
            }

            var before = "u.listen(" + element(element) + ", " + JsWriter.string(event.jsName()) + ", ";
            var after = ", " + event.delegated() + ");";
            switch (event.handler()) {
                case HandlerExpression handler -> handler(js, before, handler, after);
                case VariableExpression variable when variable.kind() == VariableKind.PROP ->
                        js.line(before + expressions.value(variable) + after);
                case CallbackReference reference -> js.line(before + expressions.value(reference) + after);
                case ConditionExpression choice -> {
                    var name = JsNames.choice(element.address(), i);
                    js.open("const " + name + " = () => {");
                    chosen(js, choice);
                    js.close("};");
                    js.line(before + "(event) => " + name + "()?.(event)" + after);
                }
                default -> throw new IllegalArgumentException("The event '" + event.htmlName() + "' has no handler expression and no callback prop, but " + event.handler());
            }
        }
    }

    private void chosen(JsWriter js, Expression value) {
        switch (value) {
            case HandlerExpression handler -> handler(js, "return ", handler, ";");
            case ConditionExpression choice -> {
                js.open("if (" + expressions.value(choice.condition()) + ") {");
                chosen(js, choice.left());
                js.close("}");
                chosen(js, choice.right());
            }
            default -> js.line("return " + expressions.value(value) + ";");
        }
    }

    private void handler(JsWriter js, String before, HandlerExpression handler, String after) {
        var runs = ServerRuns.in(handler.body());
        if (runs.isEmpty()) {
            expressions.statements().handler(js, before, handler, after);
        } else {
            var status = JsServerHandler.status(handler);
            new JsServerHandler(expressions, new ServerCalls(hashes, runs), status).print(js, before + "queue(" + status + ", ", handler, ")" + after);
        }
    }

    private List<Binding> bindings(BoundElement element) {
        var bindings = new ArrayList<Binding>();
        var e = element(element);
        for (var attribute : element.attributes()) {
            if (!Constant.is(attribute.value())) {
                var runtimeName = attribute.kind() == AttributeKind.URL ? RuntimeName.URL_PROPERTY : RuntimeName.PROPERTY;
                bindings.add(new Binding(runtimeName, e + ", " + JsWriter.string(attribute.jsName()) + ", ", attribute.value()));
            }
        }

        for (var style : element.styles()) {
            if (!Constant.is(style.value())) {
                bindings.add(new Binding(RuntimeName.STYLE_VALUE, e + ", " + JsWriter.string(style.name()) + ", ", style.value()));
            }
        }

        if (element.hasText()) {
            bindings.add(new Binding(RuntimeName.TEXT, e + ", ", element.text()));
        }

        return bindings;
    }

    private BindingMode mode(Expression value, String item, Locals locals) {
        var refs = locals.dependenciesOf(value);
        if (refs.isEmpty()) return BindingMode.DIRECT;
        if (item != null && readsOnly(item, refs)) return BindingMode.ITEM_PATCH;

        return BindingMode.EFFECT;
    }

    private String hashOf(String component) {
        var hash = hashes.get(component);
        if (hash == null) {
            throw new IllegalArgumentException("The closure has no component " + component + ", and a unit uses it");
        }

        return hash;
    }

    private String element(BoundElement element) {
        return JsNames.element(element.address());
    }

    private static boolean readsOnly(String item, Set<String> refs) {
        var facets = VariableExpression.itemRef(item) + "#";

        return refs.stream().allMatch(it -> it.startsWith(facets));
    }

    private void addUnset(String name, List<Map.Entry<String, Expression>> props) {
        var component = components.get(name);
        if (component == null) return;

        var given = props.stream()
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());

        for (var prop : Props.unset(component.props(), readersOf(component), given)) {
            props.add(Map.entry(prop.name(), prop.value()));
        }
    }

    private static List<Expression> readersOf(ComponentBlueprint component) {
        var readers = new ArrayList<Expression>();
        readers.add(component.view());
        component.queries().forEach(it -> readers.addAll(it.expressions()));

        return readers;
    }

    private boolean isCallback(String name, String prop) {
        var component = components.get(name);

        return component != null && component.props().stream()
                .anyMatch(it -> it.isCallback() && it.name().equals(prop));
    }

}
