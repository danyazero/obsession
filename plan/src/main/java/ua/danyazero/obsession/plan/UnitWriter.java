package ua.danyazero.obsession.plan;

import ua.danyazero.obsession.blueprint.Argument;
import ua.danyazero.obsession.blueprint.LiteralKind;
import ua.danyazero.obsession.blueprint.Target;
import ua.danyazero.obsession.blueprint.expression.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class UnitWriter {

    private final String owner;
    private final List<LocalPlan> locals = new ArrayList<>();
    private int addresses;
    private int boundaries;
    private int slots;

    private UnitWriter(String owner) {
        this.owner = owner;
    }

    static UnitWriter of(String owner) {
        return new UnitWriter(owner);
    }

    UnitPlan unit(UnitKind kind, List<PlanNode> roots) {
        return new UnitPlan(owner, kind, locals, roots);
    }

    List<PlanNode> nodes(List<Expression> siblings) {
        var nodes = new ArrayList<PlanNode>();
        for (var sibling : siblings) {
            nodes.add(node(sibling));
        }

        return nodes;
    }

    private PlanNode node(Expression expression) {
        return switch (expression) {
            case ElementNode element -> element(element);
            case TextNode text -> text(text);
            case SlotExpression slot -> new SlotPlan(slot.name(), slots++);
            case ComponentReference reference -> component(reference);
            case EachNode each -> list(each);
            case ConditionExpression condition -> show(condition);
            case LetExpression let -> node(declare(let));
            default -> throw new UnsupportedNodeException(owner, expression.getClass().getSimpleName());
        };
    }

    private ShowPlan show(ConditionExpression condition) {
        var id = nextBoundary();

        return new ShowPlan(id, condition.condition(), branch(condition.left()), branch(condition.right()));
    }

    private UnitPlan branch(Expression branch) {
        var writer = new UnitWriter(owner);
        var roots = isNull(branch) ? List.<PlanNode>of() : List.of(writer.branchRoot(branch));

        return writer.unit(UnitKind.BRANCH, roots);
    }

    private PlanNode branchRoot(Expression branch) {
        return switch (branch) {
            case ElementNode element -> element(element);
            case ComponentReference reference -> component(reference);
            case SlotExpression slot -> new SlotPlan(slot.name(), slots++);
            case ConditionExpression condition -> show(condition);
            case EachNode each -> list(each);
            case LetExpression let -> branchRoot(declare(let));
            default -> throw new UnsupportedNodeException(owner, "a branch that is " + branch.getClass().getSimpleName());
        };
    }

    private ElementPlan element(ElementNode element) {
        var text = boundText(element);

        if (
                text.isEmpty()
                && element.events().isEmpty()
                && Constant.all(element.attributes(), element.styles())
        ) {
            return new PlainElement(
                    element.tag(), element.kind(), element.attributes(),
                    element.styles(), nodes(element.children())
            );
        }

        var address = new Address(addresses++);
        var children = text.isPresent()
                ? List.<PlanNode>of()
                : nodes(element.children());

        return new BoundElement(
                element.tag(), element.kind(), address, element.attributes(),
                element.events(), element.styles(), children, text.orElse(null)
        );
    }

    private PlanNode text(TextNode text) {
        if (text.value() instanceof LiteralExpression literal) {
            return new StaticText(literal);
        }

        return new BoundaryText(nextBoundary(), text.value());
    }

    private ComponentPlan component(ComponentReference reference) {
        var id = nextBoundary();

        return new ComponentPlan(reference.qualifiedName(), id, arguments(reference));
    }

    private ListPlan list(EachNode each) {
        var id = nextBoundary();
        var writer = new UnitWriter(owner);
        var row = writer.unit(UnitKind.ITEM, List.of(writer.row(each.body())));

        return new ListPlan(
                id, each.source(), each.item().name(), each.itemType(),
                each.key(), each.itemReads(), row
        );
    }

    private ContentPlan content(String slot, Expression value) {
        var id = nextBoundary();

        if (value instanceof TextNode text && !text.isStatic()) {
            return new TextContent(slot, id, text.value());
        }

        var writer = new UnitWriter(owner);
        var unit = writer.unit(UnitKind.SLOT, writer.nodes(List.of(value)));

        return new FragmentContent(slot, id, unit);
    }

    private List<ArgumentPlan> arguments(ComponentReference reference) {
        var arguments = new ArrayList<ArgumentPlan>();

        for (var argument : reference.arguments()) {
            if (isView(argument.value())) {
                arguments.add(view(argument));
            } else {
                arguments.add(ValueArgument.of(argument));
            }
        }

        return arguments;
    }

    private PlanNode row(Expression body) {
        return switch (body) {
            case ElementNode element -> element(element);
            case ComponentReference reference -> new RowComponent(reference.qualifiedName(), arguments(reference));
            case LetExpression let -> row(declare(let));
            default -> throw new UnsupportedNodeException(owner, "a row that is " + body.getClass().getSimpleName());
        };
    }

    private Expression declare(LetExpression let) {
        for (var binding : let.bindings()) {
            locals.add(new LocalPlan(binding.name(), binding.type(), binding.value()));
        }

        return let.body();
    }

    private static Optional<Expression> boundText(ElementNode element) {
        var children = element.children();

        if (
                children.size() == 1
                && children.getFirst() instanceof TextNode text
                && !text.isStatic()
        ) {
            return Optional.of(text.value());
        }

        return Optional.empty();
    }

    private ArgumentPlan view(Argument argument) {
        var contents = new ArrayList<ContentPlan>();

        for (var target : argument.targets()) {
            if (target instanceof Target.Prop(String field)) {
                contents.add(content(field, argument.value()));
            }
        }

        return new ViewArgument(argument.type(), contents);
    }

    private BoundaryId nextBoundary() {
        return new BoundaryId(boundaries++);
    }

    private static boolean isNull(Expression value) {
        return value instanceof LiteralExpression literal && literal.kind() == LiteralKind.NULL;
    }

    private static boolean isView(Expression value) {
        return value instanceof ElementNode
               || value instanceof TextNode
               || value instanceof ComponentReference
               || value instanceof LetExpression let && isView(let.body())
               || value instanceof ConditionExpression condition
                  && (isView(condition.left()) || isView(condition.right()));
    }
}
