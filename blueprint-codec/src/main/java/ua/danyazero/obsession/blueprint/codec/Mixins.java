package ua.danyazero.obsession.blueprint.codec;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import ua.danyazero.obsession.blueprint.ComponentUnit;
import ua.danyazero.obsession.blueprint.HeadUnit;
import ua.danyazero.obsession.blueprint.ListKey;
import ua.danyazero.obsession.blueprint.ListStage;
import ua.danyazero.obsession.blueprint.ParamType;
import ua.danyazero.obsession.blueprint.RuleScope;
import ua.danyazero.obsession.blueprint.Target;
import ua.danyazero.obsession.blueprint.expression.*;
import ua.danyazero.obsession.blueprint.type.TypeRef;

final class Mixins {

    private Mixins() {
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "t")
    @JsonSubTypes({
            @Type(value = BinaryExpression.class, name = "bin"),
            @Type(value = TruncatingDivide.class, name = "tdiv"),
            @Type(value = IntegralRemainder.class, name = "irem"),
            @Type(value = JavaDouble.class, name = "jdbl"),
            @Type(value = JavaFloat.class, name = "jflt"),
            @Type(value = NonNull.class, name = "nn"),
            @Type(value = NumericCast.class, name = "cast"),
            @Type(value = ArithmeticResult.class, name = "arith"),
            @Type(value = LiteralExpression.class, name = "lit"),
            @Type(value = VariableExpression.class, name = "var"),
            @Type(value = AssignmentExpression.class, name = "asg"),
            @Type(value = ConditionExpression.class, name = "cond"),
            @Type(value = ParenthesisExpression.class, name = "par"),
            @Type(value = UnaryExpression.class, name = "un"),
            @Type(value = MemberExpression.class, name = "mem"),
            @Type(value = EnumConstantExpression.class, name = "enum"),
            @Type(value = Attribute.class, name = "attr"),
            @Type(value = EventAttribute.class, name = "evt"),
            @Type(value = StyleVariable.class, name = "svar"),
            @Type(value = ElementNode.class, name = "el"),
            @Type(value = TextNode.class, name = "text"),
            @Type(value = HeadNode.class, name = "head"),
            @Type(value = HandlerExpression.class, name = "handler"),
            @Type(value = BlockExpression.class, name = "block"),
            @Type(value = ComponentReference.class, name = "ref"),
            @Type(value = SlotExpression.class, name = "slot"),
            @Type(value = EachNode.class, name = "each"),
            @Type(value = LetExpression.class, name = "let"),
            @Type(value = RefRead.class, name = "read"),
            @Type(value = ItemPlace.class, name = "place"),
            @Type(value = RefAction.class, name = "action"),
            @Type(value = RecordPatch.class, name = "patch"),
            @Type(value = ListQuery.class, name = "query"),
            @Type(value = ListSize.class, name = "size"),
            @Type(value = ListSnapshot.class, name = "tolist"),
            @Type(value = RecordValue.class, name = "record"),
            @Type(value = ListAdd.class, name = "add"),
            @Type(value = ListClear.class, name = "lclear"),
            @Type(value = ListRemoveIf.class, name = "rmif"),
            @Type(value = ListSum.class, name = "sum"),
            @Type(value = CallbackCall.class, name = "callback"),
            @Type(value = ComponentMethodCall.class, name = "method"),
            @Type(value = FunctionCall.class, name = "function"),
            @Type(value = CallbackReference.class, name = "cbref"),
            @Type(value = ListValue.class, name = "listv"),
            @Type(value = StandardCall.class, name = "std"),
            @Type(value = LocalDeclaration.class, name = "local"),
            @Type(value = IfStatement.class, name = "if"),
            @Type(value = ReturnStatement.class, name = "return"),
            @Type(value = TryStatement.class, name = "try"),
            @Type(value = ServerRun.class, name = "run"),
            @Type(value = StatusRead.class, name = "status"),
            @Type(value = FailedWith.class, name = "failed"),
            @Type(value = DetailsOf.class, name = "details"),
            @Type(value = ClearError.class, name = "clear"),
            @Type(value = QueryData.class, name = "qdata"),
            @Type(value = QueryRefetch.class, name = "refetch"),
            @Type(value = SharedConstant.class, name = "const"),
            @Type(value = ClientCall.class, name = "client"),
            @Type(value = IsomorphicCall.class, name = "iso"),
            @Type(value = WidgetMount.class, name = "mount"),
            @Type(value = WidgetRead.class, name = "widget"),
            @Type(value = WidgetCall.class, name = "wcall")
    })
    interface ExpressionMixin {
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "t")
    @JsonSubTypes({
            @Type(value = ComponentUnit.class, name = "component"),
            @Type(value = HeadUnit.class, name = "head")
    })
    interface UnitMixin {
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "t")
    @JsonSubTypes({
            @Type(value = RuleScope.Plain.class, name = "plain"),
            @Type(value = RuleScope.Pseudo.class, name = "pseudo"),
            @Type(value = RuleScope.Grouped.class, name = "grouped")
    })
    interface RuleScopeMixin {
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "t")
    @JsonSubTypes({
            @Type(value = Target.Prop.class, name = "prop"),
            @Type(value = Target.StateSeed.class, name = "seed"),
            @Type(value = Target.Bound.class, name = "bound")
    })
    interface TargetMixin {
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "t")
    @JsonSubTypes({
            @Type(value = ListStage.Where.class, name = "where"),
            @Type(value = ListStage.SortedBy.class, name = "sort"),
            @Type(value = ListStage.Reversed.class, name = "reverse")
    })
    interface ListStageMixin { }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "t")
    @JsonSubTypes({
            @Type(value = ListKey.Field.class, name = "field"),
            @Type(value = ListKey.Item.class, name = "item")
    })
    interface ListKeyMixin { }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "t")
    @JsonSubTypes({
            @Type(value = TypeRef.Primitive.class, name = "primitive"),
            @Type(value = TypeRef.Declared.class, name = "declared"),
            @Type(value = TypeRef.Array.class, name = "array"),
            @Type(value = TypeRef.Wildcard.class, name = "wildcard"),
            @Type(value = TypeRef.Null.class, name = "null")
    })
    interface TypeRefMixin { }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "t")
    @JsonSubTypes({
            @Type(value = ParamType.StringType.class, name = "string"),
            @Type(value = ParamType.IntType.class, name = "int"),
            @Type(value = ParamType.LongType.class, name = "long"),
            @Type(value = ParamType.BooleanType.class, name = "boolean"),
            @Type(value = ParamType.EnumType.class, name = "enum")
    })
    interface ParamTypeMixin { }
}
