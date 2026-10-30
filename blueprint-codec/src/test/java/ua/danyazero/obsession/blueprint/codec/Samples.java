package ua.danyazero.obsession.blueprint.codec;

import java.util.List;

import ua.danyazero.obsession.blueprint.*;
import ua.danyazero.obsession.blueprint.expression.AssignmentExpression;
import ua.danyazero.obsession.blueprint.expression.Attribute;
import ua.danyazero.obsession.blueprint.expression.BinaryExpression;
import ua.danyazero.obsession.blueprint.expression.BlockExpression;
import ua.danyazero.obsession.blueprint.expression.ComponentReference;
import ua.danyazero.obsession.blueprint.expression.ConditionExpression;
import ua.danyazero.obsession.blueprint.expression.ElementNode;
import ua.danyazero.obsession.blueprint.expression.EnumConstantExpression;
import ua.danyazero.obsession.blueprint.expression.EventAttribute;
import ua.danyazero.obsession.blueprint.expression.Expression;
import ua.danyazero.obsession.blueprint.expression.HandlerExpression;
import ua.danyazero.obsession.blueprint.expression.JavaDouble;
import ua.danyazero.obsession.blueprint.expression.LiteralExpression;
import ua.danyazero.obsession.blueprint.expression.MemberExpression;
import ua.danyazero.obsession.blueprint.expression.ParenthesisExpression;
import ua.danyazero.obsession.blueprint.expression.StyleVariable;
import ua.danyazero.obsession.blueprint.expression.TagKind;
import ua.danyazero.obsession.blueprint.expression.TextNode;
import ua.danyazero.obsession.blueprint.expression.TruncatingDivide;
import ua.danyazero.obsession.blueprint.expression.UnaryExpression;
import ua.danyazero.obsession.blueprint.expression.VariableExpression;

final class Samples {

    static final Position AT = new Position(3, 7);

    static final Expression ONE = new LiteralExpression(1, LiteralKind.INT, AT);
    static final Expression COUNT = new VariableExpression(
        "count",
        VariableKind.STATE,
        AT
    );

    static final List<ConstructorBinding> CONSTRUCTORS = List.of(
            new ConstructorBinding(
                    List.of("java.lang.String", "java.lang.Runnable", "int"),
                    List.of(
                            ParameterBinding.of(new Target.Prop("label")),
                            ParameterBinding.of(new Target.Prop("onDone")),
                            ParameterBinding.of(new Target.StateSeed("count"))
                    )
            ),
            new ConstructorBinding(
                    List.of("java.lang.String", "int"),
                    List.of(ParameterBinding.of(new Target.Prop("label")), ParameterBinding.SERVER_ONLY)
            )
    );

    private static final HandlerExpression HANDLER = new HandlerExpression(
        List.of(new VariableExpression("e", VariableKind.EVENT, AT)),
        new BlockExpression(
            List.of(
                new AssignmentExpression(
                    COUNT,
                    new BinaryExpression(COUNT, BinaryOperator.ADD, ONE, AT),
                    AT
                )
            ),
            AT
        ),
        AT
    );
    private static final Attribute ATTRIBUTE = new Attribute(
        "class",
        "className",
        new LiteralExpression("a", LiteralKind.STRING, AT),
        AttributeKind.CLASS,
        AT
    );
    private static final EventAttribute EVENT = new EventAttribute(
        "onclick",
        "onclick",
        HANDLER,
        AT
    );
    private static final StyleVariable STYLE = new StyleVariable("--gap", ONE);
    private static final TextNode TEXT = new TextNode(COUNT, AT);

    private Samples() {}

    static List<Expression> expressions() {
        return List.of(
            new BinaryExpression(COUNT, BinaryOperator.ADD, ONE, AT),
            new TruncatingDivide(COUNT, ONE, AT),
            new JavaDouble(ONE),
            new LiteralExpression("s", LiteralKind.STRING, AT),
            COUNT,
            new AssignmentExpression(COUNT, ONE, AT),
            new ConditionExpression(COUNT, ONE, ONE, AT),
            new ParenthesisExpression(ONE),
            new UnaryExpression(UnaryOperator.NEGATE, ONE, AT),
            new MemberExpression("name", COUNT, AT),
            new EnumConstantExpression("app.Theme", "DARK", AT),
            ATTRIBUTE,
            EVENT,
            STYLE,
            element(),
            TEXT,
            HANDLER,
            new BlockExpression(List.of(ONE), AT),
            new ComponentReference(
                "app.Row",
                List.of(new FieldValue("label", ONE)),
                List.of(new FieldValue("seed", COUNT)),
                AT
            )
        );
    }

    static ElementNode element() {
        return new ElementNode(
            "div",
            TagKind.NORMAL,
            List.of(ATTRIBUTE),
            List.of(EVENT),
            List.of(STYLE),
            List.of(TEXT),
            AT
        );
    }

    static ComponentUnit unitWith(Expression view) {
            return new ComponentUnit(new ComponentBlueprint("app.Counter", "Counter", "Counter.java", true,
                    List.of(new StateField("count", "int", ONE), new StateField("later", "int", null)),
                    List.of(new PropField("label", "String", false), new PropField("onDone", "Runnable", true)),
                    CONSTRUCTORS,
                    List.of(new CssRule("c1", RuleScope.PLAIN, "color", "red", 1),
                            new CssRule("c2", new RuleScope.Pseudo(":hover", 1), "color", "blue", 1),
                            new CssRule("c3", new RuleScope.Grouped("CARD", "hover", 2), "color", "green", 1)),
                    view));
        }
    
        static ComponentUnit counter() {
            return unitWith(element());
        }
    
        static ComponentUnit literal(Object value, LiteralKind kind) {
            return unitWith(new LiteralExpression(value, kind, Position.NONE));
        }
    
        static ComponentUnit nested(int depth) {
            Expression view = ONE;
            for (int i = 0; i < depth; i++) view = new ParenthesisExpression(view);
            return unitWith(view);
        }
}
