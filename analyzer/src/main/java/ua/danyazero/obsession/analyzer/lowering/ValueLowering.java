package ua.danyazero.obsession.analyzer.lowering;

import com.sun.source.tree.*;
import ua.danyazero.obsession.analyzer.Javac;
import ua.danyazero.obsession.analyzer.Scope;
import ua.danyazero.obsession.api.diagnostics.Diagnostics;
import ua.danyazero.obsession.blueprint.QueryUseKind;
import ua.danyazero.obsession.blueprint.BinaryOperator;
import ua.danyazero.obsession.blueprint.FieldValue;
import ua.danyazero.obsession.blueprint.NumericType;
import ua.danyazero.obsession.blueprint.UnaryOperator;
import ua.danyazero.obsession.blueprint.VariableKind;
import ua.danyazero.obsession.blueprint.diagnostics.ErrorCode;
import ua.danyazero.obsession.blueprint.expression.*;

import javax.lang.model.element.*;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static ua.danyazero.obsession.analyzer.lowering.VariableLowering.isInlinedConstant;

public class ValueLowering {
    private static final String ERROR_DETAILS = "ua.danyazero.obsession.api.action.ErrorDetails";

    private final Javac javac;
    private final RefLowering refs;
    private final PlaceLowering places;
    private final ListLowering lists;
    private final HelperLowering helpers;
    private final FunctionLowering methods;
    private final RunLowering runs;
    private final StatusLowering statuses;
    private final StandardLowering standards;
    private final QueryUseLowering queries;
    private final JsCallLowering functions;
    private final WidgetRefLowering widgets;
    private final NullChecks nulls;
    private final VariableLowering variables;
    private final LiteralLowering literals;
    private final Diagnostics diagnostics;

    public ValueLowering(Javac javac, VariableLowering variables, LiteralLowering literals, Diagnostics diagnostics) {
        this.javac = javac;
        this.variables = variables;
        this.literals = literals;
        this.diagnostics = diagnostics;
        this.nulls = new NullChecks(javac);
        this.lists = new ListLowering(javac, this, nulls, diagnostics);
        this.refs = new RefLowering(javac, this, variables, diagnostics);
        this.places = new PlaceLowering(javac, variables);
        this.helpers = new HelperLowering(javac, this, diagnostics);
        this.methods = new FunctionLowering(javac, this, helpers, diagnostics);
        this.runs = new RunLowering(javac, this, diagnostics);
        this.queries = new QueryUseLowering(javac, diagnostics);
        this.statuses = new StatusLowering(javac, queries, diagnostics);
        this.functions = new JsCallLowering(javac, this, variables, diagnostics);
        this.widgets = new WidgetRefLowering(javac, diagnostics);
        this.standards = new StandardLowering(javac, this, nulls, diagnostics);
    }

    public Expression lower(Tree tree, Scope scope) {
        if (isServerValue(tree, scope)) return runs.value(tree, scope);

        var advancedScope = scope.at(tree);

        return switch (tree) {
            case VariableTree variable -> variables.lower(variable, advancedScope);
            case LiteralTree literal -> literals.lower(literal.getValue(), advancedScope);
            case AssignmentTree assignment -> lowerAssignment(assignment, advancedScope);
            case ConditionalExpressionTree conditional -> lowerConditional(conditional, advancedScope);
            case CompoundAssignmentTree assignment -> lowerCompoundAssignment(assignment, advancedScope);
            case BinaryTree binary -> lowerBinary(binary, advancedScope);
            case UnaryTree unary -> lowerUnary(unary, advancedScope);
            case MemberSelectTree member -> lowerMember(member, advancedScope);
            case IdentifierTree identifier -> lowerIdentifier(identifier, advancedScope);
            case MethodInvocationTree invocation -> lowerInvocation(invocation, advancedScope);
            case ParenthesizedTree parenthesized -> lowerParenthesized(parenthesized, advancedScope);
            case TypeCastTree cast -> lowerCast(cast, advancedScope);
            case NewClassTree created -> lowerRecord(created, advancedScope);
            default -> diagnostics.error(scope.advance(tree), ErrorCode.VALUE_UNSUPPORTED, tree);
        };
    }

    public Expression lowerChecked(Tree tree, Scope scope) {
        return nulls.checked(lower(tree, scope), scope.at(tree));
    }

    public Expression lowerUnboxed(Tree tree, Scope scope) {
        return nulls.unboxed(lower(tree, scope), scope.at(tree));
    }

    public Expression lowerAssigned(Tree tree, TypeMirror target, Scope scope) {
        var value = nulls.assigned(lower(tree, scope), scope.at(tree), target);

        return widenToFloat(value, tree, target, scope);
    }

    public Expression lowerText(Tree tree, Scope scope) {
        var operandScope = scope.at(tree);
        var type = javac.typeOf(operandScope);
        var hasSameText = javac.hasSameTextInBrowser(type);

        if (!hasSameText && tree instanceof ParenthesizedTree parenthesized)
            return textInParentheses(parenthesized, operandScope);
        if (!hasSameText && tree instanceof ConditionalExpressionTree conditional)
            return textCondition(conditional, operandScope);

        var expression = lower(tree, operandScope);
        if (expression.isError()) return Expression.ERROR;

        if (!hasSameText)
            return diagnostics.error(operandScope.path(), ErrorCode.VALUE_TEXT_OBJECT, tree, javac.printedName(type));

        return javac.isFloating(type) ? javaText(expression, type) : expression;
    }

    Optional<Expression> referencedAction(MemberReferenceTree reference, List<VariableExpression> arguments, Scope scope) {
        if (
                !(javac.elementOf(scope) instanceof ExecutableElement method)
                || javac.elementOf(scope.advance(reference.getQualifierExpression())) instanceof TypeElement
        ) {
            return Optional.empty();
        }

        var change = Marker.LIST_CHANGE.of(method);
        if (change.isPresent()) return lists.change(reference, change.get(), arguments, scope);
        if (Marker.QUERY_USE.isOn(method, QueryUseKind.REFETCH)) {
            return Optional.of(queries.refetch(scope.at(reference.getQualifierExpression()), scope));
        }

        return Marker.REF_ACTION.of(method).flatMap(it -> refs.action(reference, it, arguments, scope));
    }

    Optional<Expression> referencedCallback(MemberReferenceTree reference, Scope scope) {
        var receiver = scope.at(reference.getQualifierExpression());
        if (!(javac.elementOf(scope) instanceof ExecutableElement method) || !isFunctionOfAField(method, receiver)) {
            return Optional.empty();
        }

        var callback = lower(reference.getQualifierExpression(), scope);
        if (callback.isError()) return Optional.of(Expression.ERROR);

        return callback instanceof VariableExpression variable && variable.kind() == VariableKind.PROP
                ? Optional.of(new CallbackReference(callback, method.getSimpleName().toString(), javac.positionOf(scope.path())))
                : Optional.empty();
    }

    Optional<Expression> lowerPlace(ExpressionTree tree, Scope scope) {
        return places.lower(tree, scope);
    }

    public Expression lowerRef(Tree tree, Scope scope) {
        return refs.ref(tree, scope);
    }

    boolean isBrowserCall(MethodInvocationTree invocation, Scope scope) {
        return switch (callOf(invocation, scope)) {
            case HELPER, CLIENT_FUNCTION, STATUS, LIST_CHANGE, EDIT_STEP, REF_ACTION, QUERY_REFETCH, WIDGET_READ, WIDGET_CALL, ELEMENT_CALL, CALLBACK -> true;
            case LIST_OF, ISOMORPHIC_FUNCTION, FUNCTION, LIBRARY_METHOD, OWN_ACCESSOR, CATCH_PARAMETER, SERVER, LIST_STEP, LIST_READ, REF_READ, QUERY_DATA, RECORD_ACCESSOR, STANDARD, OTHER -> false;
        };
    }

    private Call callOf(MethodInvocationTree invocation, Scope scope) {
        if (!(javac.elementOf(scope) instanceof ExecutableElement method)) return Call.OTHER;
        if (javac.isListOf(method)) return Call.LIST_OF;
        if (StatusLowering.isStatusFunction(method)) return Call.STATUS;
        if (javac.variableOf(scope).isPresent()) return Call.OWN_ACCESSOR;
        if (helpers.isHelperCall(invocation, scope)) return Call.HELPER;
        if (JsCallLowering.isClientFunction(method)) return Call.CLIENT_FUNCTION;
        if (JsCallLowering.isFunction(method)) return Call.ISOMORPHIC_FUNCTION;
        if (methods.isFunction(method)) return Call.FUNCTION;
        if (methods.isOfLibrary(method)) return Call.LIBRARY_METHOD;
        if (!(invocation.getMethodSelect() instanceof MemberSelectTree select)) return Call.OTHER;

        var receiver = scope.at(select).at(select.getExpression());
        if (isCatchParameter(receiver)) return Call.CATCH_PARAMETER;
        if (Uses.any(javac, scope.dependencies(), receiver.path())) return Call.SERVER;

        if (Marker.LIST_STEP.isOn(method)) return Call.LIST_STEP;
        if (Marker.LIST_READ.isOn(method)) return Call.LIST_READ;
        if (Marker.LIST_CHANGE.isOn(method)) return Call.LIST_CHANGE;
        if (Marker.EDIT_STEP.isOn(method)) return Call.EDIT_STEP;
        if (Marker.REF_READ.isOn(method)) return Call.REF_READ;
        if (Marker.REF_ACTION.isOn(method)) return Call.REF_ACTION;
        if (Marker.QUERY_USE.isOn(method, QueryUseKind.DATA)) return Call.QUERY_DATA;
        if (Marker.QUERY_USE.isOn(method, QueryUseKind.REFETCH)) return Call.QUERY_REFETCH;
        if (javac.isWidgetRead(method)) return Call.WIDGET_READ;
        if (isWidgetMethod(method) && widgets.isRead(select.getExpression(), scope.at(select))) return Call.WIDGET_CALL;
        if (javac.isElementMethod(method)) return Call.ELEMENT_CALL;
        if (javac.isRecordAccessor(method)) return Call.RECORD_ACCESSOR;
        if (standards.isStandard(method)) return Call.STANDARD;
        if (isCallbackMethod(method, receiver)) return Call.CALLBACK;

        return Call.OTHER;
    }

    private Expression lowerRecord(NewClassTree tree, Scope scope) {
        if (
                tree.getClassBody() != null
                || !(javac.elementOf(scope) instanceof ExecutableElement constructor)
                || !javac.isCanonicalConstructor(constructor)
        ) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_NEW_UNSUPPORTED, tree);
        }

        var fields = new ArrayList<FieldValue>();
        for (int i = 0; i < tree.getArguments().size(); i++) {
            var value = lowerAssigned(tree.getArguments().get(i), constructor.getParameters().get(i).asType(), scope);
            if (value.isError()) return Expression.ERROR;

            fields.add(new FieldValue(constructor.getParameters().get(i).getSimpleName().toString(), value));
        }

        return new RecordValue(
                javac.typeRefOf(javac.typeOf(scope)),
                fields,
                javac.positionOf(scope.path())
        );
    }

    private Expression lowerIdentifier(IdentifierTree identifier, Scope scope) {
        if (Javac.isThis(identifier)) return diagnostics.error(scope.path(), ErrorCode.VALUE_UNSUPPORTED, identifier);
        if (isCatchParameter(scope)) {
            return diagnostics.error(scope.path(), ErrorCode.STMT_CATCH_PARAMETER_USE, identifier.getName().toString());
        }

        if (queries.isQuery(scope)) {
            return diagnostics.error(scope.path(), ErrorCode.QUERY_AS_VALUE, javac.nameOf(scope).toString());
        }
        if (widgets.isRef(scope)) {
            return diagnostics.error(scope.path(), ErrorCode.JS_WIDGET_REF_AS_VALUE, identifier);
        }

        return refs.isRef(scope)
                ? diagnostics.error(scope.path(), ErrorCode.VALUE_REF_BARE, javac.nameOf(scope))
                : variables.lower(identifier, scope);
    }

    private Expression lowerInvocation(MethodInvocationTree invocation, Scope scope) {
        var call = callOf(invocation, scope);

        return switch (call) {
            case LIST_OF -> listOf(invocation, scope);
            case HELPER -> helpers.lower(invocation, scope);
            case CLIENT_FUNCTION, ISOMORPHIC_FUNCTION -> functions.lower(invocation, scope);
            case FUNCTION -> methods.lower(invocation, scope);
            case LIBRARY_METHOD -> diagnostics.error(scope.path(), ErrorCode.VALUE_METHOD_OF_LIBRARY, javac.methodOf(scope).getSimpleName());
            case OWN_ACCESSOR -> ownField(invocation, scope);
            case STATUS -> statuses.lower(invocation, scope);
            case OTHER -> diagnostics.error(scope.path(), ErrorCode.VALUE_UNSUPPORTED, invocation);
            default -> memberCall(call, invocation, (MemberSelectTree) invocation.getMethodSelect(), scope);
        };
    }

    private Expression ownField(MethodInvocationTree accessor, Scope scope) {
        return refs.isRef(scope)
                ? diagnostics.error(scope.path(), ErrorCode.VALUE_REF_BARE, accessor)
                : variables.lowerVariable(javac.variableOf(scope).orElseThrow(), scope);
    }

    private Expression memberCall(Call call, MethodInvocationTree invocation, MemberSelectTree select, Scope scope) {
        var method = javac.methodOf(scope);
        var receiver = scope.at(select).at(select.getExpression());

        return switch (call) {
            case CATCH_PARAMETER -> readCatchParameter(select, receiver, scope);
            case SERVER -> diagnostics.error(receiver.path(), ErrorCode.STMT_HANDLER_SERVER_UNSUPPORTED, select.getExpression().toString());
            case LIST_STEP -> lists.step(invocation, select, Marker.LIST_STEP.of(method).orElseThrow(), scope);
            case LIST_READ -> lists.read(invocation, select, Marker.LIST_READ.of(method).orElseThrow(), scope);
            case LIST_CHANGE -> lists.change(invocation, select, Marker.LIST_CHANGE.of(method).orElseThrow(), scope);
            case EDIT_STEP -> refs.edit(invocation, select, Marker.EDIT_STEP.of(method).orElseThrow(), scope);
            case REF_READ -> refs.read(select, Marker.REF_READ.of(method).orElseThrow(), scope);
            case REF_ACTION -> refs.action(invocation, select, Marker.REF_ACTION.of(method).orElseThrow(), scope);
            case QUERY_DATA -> queries.data(receiver, scope);
            case QUERY_REFETCH -> queries.refetch(receiver, scope);
            case WIDGET_READ -> diagnostics.error(scope.path(), ErrorCode.JS_WIDGET_REF_READ, invocation);
            case WIDGET_CALL -> widgetCall(invocation, select, scope);
            case ELEMENT_CALL -> elementCall(select, scope);
            case RECORD_ACCESSOR -> memberAccess(select, scope);
            case STANDARD -> standards.lower(invocation, select, scope);
            case CALLBACK -> callbackCall(invocation, select, scope);
            case LIST_OF, HELPER, CLIENT_FUNCTION, ISOMORPHIC_FUNCTION, FUNCTION, LIBRARY_METHOD, OWN_ACCESSOR, STATUS, OTHER -> throw new IllegalStateException("A call without a receiver is not a member call, but it is " + call);
        };
    }

    private Expression readCatchParameter(MemberSelectTree select, Scope receiver, Scope scope) {
        var member = switch (select.getIdentifier().toString()) {
            case "getMessage" -> "message";
            case "details" -> javac.isAssignable(javac.typeOf(receiver), ERROR_DETAILS) ? "details" : null;
            default -> null;
        };
        if (member == null) {
            return diagnostics.error(scope.path(), ErrorCode.STMT_CATCH_PARAMETER_USE, javac.nameOf(receiver).toString());
        }

        var parameter = variables.lower(select.getExpression(), receiver);
        return new MemberExpression(member, parameter, javac.positionOf(scope.path()));
    }

    private Expression listOf(MethodInvocationTree invocation, Scope scope) {
        var items = new ArrayList<Expression>();
        for (var argument : invocation.getArguments()) {
            var item = lower(argument, scope);
            if (item.isError()) return Expression.ERROR;

            items.add(item);
        }

        return new ListValue(items, javac.positionOf(scope.path()));
    }

    private Expression callbackCall(MethodInvocationTree invocation, MemberSelectTree select, Scope scope) {
        var callback = lower(select.getExpression(), scope.at(select));
        if (callback.isError()) return Expression.ERROR;
        if (!(callback instanceof VariableExpression variable && variable.kind() == VariableKind.PROP)) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_UNSUPPORTED, invocation);
        }

        if (!scope.inHandler()) {
            return  diagnostics.error(scope.path(), ErrorCode.VALUE_CALLBACK_CALL_OUTSIDE_HANDLER, invocation);
        }

        var parameters = javac.methodOf(scope).getParameters();
        var arguments = new ArrayList<Expression>();
        for (int i = 0; i < invocation.getArguments().size(); i++) {
            var value = lowerAssigned(invocation.getArguments().get(i), parameters.get(i).asType(), scope);
            if (value.isError()) return Expression.ERROR;

            arguments.add(value);
        }

        return new CallbackCall(callback, arguments, javac.positionOf(scope.path()));
    }

    private Expression widgetCall(MethodInvocationTree invocation, MemberSelectTree select, Scope scope) {
        var receiver = scope.at(select);
        var widget = widgets.read(select.getExpression(), receiver);
        if (widget.isError()) return Expression.ERROR;

        return functions.lowerWidgetCall(invocation, new NonNull(widget), javac.typeOf(receiver.at(select.getExpression())), scope);
    }

    private Expression elementCall(MemberSelectTree select, Scope scope) {
        var element = lowerChecked(select.getExpression(), scope.at(select));
        if (element.isError()) return Expression.ERROR;

        return new WidgetCall(element, select.getIdentifier().toString(), List.of(), javac.positionOf(scope.path()));
    }

    private Expression lowerParenthesized(ParenthesizedTree parenthesized, Scope scope) {
        var expression = lower(parenthesized.getExpression(), scope.at(parenthesized.getExpression()));
        if (expression.isError()) return Expression.ERROR;

        return new ParenthesisExpression(expression);
    }

    private Expression lowerMember(MemberSelectTree tree, Scope scope) {
        if (refs.isRef(scope)) return diagnostics.error(scope.path(), ErrorCode.VALUE_REF_BARE, javac.nameOf(scope));
        if (queries.isQuery(scope)) {
            return diagnostics.error(scope.path(), ErrorCode.QUERY_AS_VALUE, javac.nameOf(scope).toString());
        }
        if (widgets.isRef(scope)) {
            return diagnostics.error(scope.path(), ErrorCode.JS_WIDGET_REF_AS_VALUE, tree);
        }

        return switch (javac.elementOf(scope)) {
            case VariableElement element when isInlinedConstant(element) 
                        || isThisFieldAccess(tree, element) 
                        || isTypeQualified(tree, scope) ->
                    variables.lowerVariable(element, scope);
            case null, default -> memberAccess(tree, scope);
        };
    }

    private Expression lowerUnary(UnaryTree tree, Scope scope) {
        if (isStep(tree) && !canWrite(tree.getExpression(), scope)) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_WRITE_OUTSIDE_HANDLER, tree);
        }

        var operandScope = scope.at(tree.getExpression());
        var operand = lower(tree.getExpression(), operandScope);

        if (operand.isError())
            return Expression.ERROR;

        return switch (tree.getKind()) {
            case PREFIX_INCREMENT -> mutate(operand, UnaryOperator.PREFIX_INCREMENT, operandScope, scope);
            case PREFIX_DECREMENT -> mutate(operand, UnaryOperator.PREFIX_DECREMENT, operandScope, scope);
            case POSTFIX_INCREMENT -> mutate(operand, UnaryOperator.POSTFIX_INCREMENT, operandScope, scope);
            case POSTFIX_DECREMENT -> mutate(operand, UnaryOperator.POSTFIX_DECREMENT, operandScope, scope);
            case LOGICAL_COMPLEMENT ->
                    new UnaryExpression(UnaryOperator.NOT, nulls.unboxed(operand, operandScope), javac.positionOf(scope.path()));
            case UNARY_MINUS -> negated(nulls.unboxed(operand, operandScope), scope);
            case UNARY_PLUS -> nulls.unboxed(operand, operandScope);
            default -> diagnostics.error(scope.path(), ErrorCode.VALUE_OPERATOR_UNSUPPORTED, tree.getKind());
        };
    }

    private Expression lowerCast(TypeCastTree tree, Scope scope) {
        var valueScope = scope.at(tree.getExpression());
        var from = numericTypeOf(javac.unboxed(javac.typeOf(valueScope)));
        var to = numericTypeOf(javac.typeOf(scope));
        if (from == null || to == null) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_CAST_UNSUPPORTED, tree);
        }

        var value = lower(tree.getExpression(), valueScope);
        if (value.isError()) return Expression.ERROR;

        return new NumericCast(from, to, nulls.unboxed(value, valueScope), javac.positionOf(scope.path()));
    }

    private static NumericType numericTypeOf(TypeMirror type) {
        return switch (type.getKind()) {
            case BYTE -> NumericType.BYTE;
            case SHORT -> NumericType.SHORT;
            case INT -> NumericType.INT;
            case LONG -> NumericType.LONG;
            case FLOAT -> NumericType.FLOAT;
            case DOUBLE -> NumericType.DOUBLE;
            default -> null;
        };
    }

    private Expression lowerConditional(ConditionalExpressionTree tree, Scope scope) {
        var condition = lowerUnboxed(tree.getCondition(), scope);
        var type = javac.typeOf(scope);
        var whenTrue = widenToFloat(branch(tree.getTrueExpression(), scope), tree.getTrueExpression(), type, scope);
        var whenFalse = widenToFloat(branch(tree.getFalseExpression(), scope), tree.getFalseExpression(), type, scope);

        if (condition.isError() || whenTrue.isError() || whenFalse.isError()) return Expression.ERROR;

        return new ConditionExpression(condition, whenTrue, whenFalse, javac.positionOf(scope.path()));
    }

    private Expression lowerCompoundAssignment(CompoundAssignmentTree tree, Scope scope) {
        if (!canWrite(tree.getVariable(), scope)) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_WRITE_OUTSIDE_HANDLER, tree);
        }
        var target = lowerAssignmentTarget(tree.getVariable(), scope);
        if (target.isError()) return target;

        var operatorKind = compoundOperatorKind(tree);
        if (operatorKind.isEmpty())
            return diagnostics.error(scope.path(), ErrorCode.VALUE_OPERATOR_UNSUPPORTED, tree.getKind());

        if (isTextConcat(operatorKind.get(), scope)) {
            var text = combine(target, operatorKind.get(), lowerText(tree.getExpression(), scope).parenthesized(), scope);
            if (text.isError()) return text;

            return new AssignmentExpression(target, text, javac.positionOf(scope.path()));
        }

        var targetScope = scope.at(tree.getVariable());
        var rightScope = scope.at(tree.getExpression());
        var right = lower(tree.getExpression(), scope);
        if (right.isError()) return Expression.ERROR;

        var type = javac.promoted(javac.typeOf(targetScope), javac.typeOf(rightScope));
        var operation = arithmetic(new BinaryExpression(
                operand(target, tree.getVariable(), type, scope),
                operatorKind.get(),
                operand(right, tree.getExpression(), type, scope).parenthesized(),
                javac.positionOf(scope.path())
        ), type);

        return new AssignmentExpression(target, castTo(operation, type, scope), javac.positionOf(scope.path()));
    }

    private Expression lowerAssignment(AssignmentTree tree, Scope scope) {
        if (!canWrite(tree.getVariable(), scope)) {
            return diagnostics.error(scope.path(), ErrorCode.VALUE_WRITE_OUTSIDE_HANDLER, tree);
        }
        var target = lowerAssignmentTarget(tree.getVariable(), scope);
        if (target.isError()) return target;

        var value = lowerAssigned(tree.getExpression(), javac.typeOf(scope.at(tree.getVariable())), scope);
        if (value.isError()) return value;

        return new AssignmentExpression(target, value, javac.positionOf(scope.path()));
    }

    private Expression lowerBinary(BinaryTree tree, Scope scope) {
        var operatorKind = operatorKindOf(tree.getKind());

        if (operatorKind.isEmpty())
            return diagnostics.error(scope.path(), ErrorCode.VALUE_OPERATOR_UNSUPPORTED, tree.getKind());

        var isText = isTextConcat(operatorKind.get(), scope);
        var left = isText ? lowerText(tree.getLeftOperand(), scope) : lowerOperand(tree.getLeftOperand(), tree.getRightOperand(), tree, scope);
        var right = isText ? lowerText(tree.getRightOperand(), scope) : lowerOperand(tree.getRightOperand(), tree.getLeftOperand(), tree, scope);

        if (isEquality(operatorKind.get()) && !left.isError() && !right.isError()) {
            var leftType = javac.typeOf(scope.at(tree.getLeftOperand()));
            var rightType = javac.typeOf(scope.at(tree.getRightOperand()));

            if (isReferenceComparison(leftType, rightType)) {
                return diagnostics.error(scope.path(), ErrorCode.VALUE_REFERENCE_COMPARISON, tree, javac.printedName(leftType));
            }
        }

        if (!unboxesOperands(tree, scope)) {
            return combine(left, operatorKind.get(), right, scope);
        }

        var type = javac.promoted(
                javac.typeOf(scope.at(tree.getLeftOperand())),
                javac.typeOf(scope.at(tree.getRightOperand()))
        );

        return combine(
                operand(left, tree.getLeftOperand(), type, scope),
                operatorKind.get(),
                operand(right, tree.getRightOperand(), type, scope),
                scope
        );
    }

    private Expression lowerOperand(ExpressionTree operand, ExpressionTree other, BinaryTree tree, Scope scope) {
        var isNullCheck = (tree.getKind() == Tree.Kind.EQUAL_TO || tree.getKind() == Tree.Kind.NOT_EQUAL_TO)
                          && other.getKind() == Tree.Kind.NULL_LITERAL;

        return isNullCheck && widgets.isRead(operand, scope) ? widgets.read(operand, scope) : lower(operand, scope);
    }

    private Expression castTo(Expression operation, TypeMirror type, Scope scope) {
        var from = numericTypeOf(type);
        var to = numericTypeOf(javac.unboxed(javac.typeOf(scope)));
        if (from == null || to == null || from == to) return operation;

        return new NumericCast(from, to, operation, javac.positionOf(scope.path()));
    }

    private Expression widenToFloat(Expression value, Tree tree, TypeMirror target, Scope scope) {
        if (value.isError() || javac.unboxed(target).getKind() != TypeKind.FLOAT) return value;

        var at = scope.at(tree);
        var from = numericTypeOf(javac.unboxed(javac.typeOf(at)));
        if (from != NumericType.INT && from != NumericType.LONG || isExactFloat(value)) return value;

        return new NumericCast(from, NumericType.FLOAT, value, javac.positionOf(at.path()));
    }

    private Expression negated(Expression operand, Scope scope) {
        var negation = new UnaryExpression(UnaryOperator.NEGATE, operand, javac.positionOf(scope.path()));
        var type = javac.typeOf(scope);

        return type.getKind() == TypeKind.FLOAT ? negation : narrowToJavaType(negation, type);
    }

    private Expression operand(Expression value, Tree tree, TypeMirror promotedType, Scope scope) {
        return widenToFloat(nulls.unboxed(value, scope.at(tree)), tree, promotedType, scope);
    }

    private Expression javaText(Expression number, TypeMirror type) {
        return javac.unboxed(type).getKind() == TypeKind.FLOAT ? new JavaFloat(number) : new JavaDouble(number);
    }

    private Expression branch(Tree tree, Scope scope) {
        var value = lower(tree, scope);

        return javac.typeOf(scope).getKind().isPrimitive() ? nulls.unboxed(value, scope.at(tree)) : value;
    }

    private Expression textCondition(ConditionalExpressionTree tree, Scope scope) {
        var condition = lowerUnboxed(tree.getCondition(), scope);
        var whenTrue = lowerText(tree.getTrueExpression(), scope);
        var whenFalse = lowerText(tree.getFalseExpression(), scope);

        if (condition.isError() || whenTrue.isError() || whenFalse.isError()) return Expression.ERROR;

        return new ConditionExpression(condition, whenTrue, whenFalse, javac.positionOf(scope.path()));
    }

    private Expression textInParentheses(ParenthesizedTree tree, Scope scope) {
        var expression = lowerText(tree.getExpression(), scope);
        if (expression.isError()) return Expression.ERROR;

        return new ParenthesisExpression(expression);
    }

    private Expression combine(Expression left, BinaryOperator kind, Expression right, Scope scope) {
        if (left.isError() || right.isError())
            return Expression.ERROR;

        if (isTextConcat(kind, scope)) {
            return Concat.join(left, right);
        }

        return arithmetic(new BinaryExpression(left, kind, right, javac.positionOf(scope.path())), javac.typeOf(scope));
    }

    private Expression arithmetic(BinaryExpression operation, TypeMirror type) {
        return switch (operation.kind()) {
            case ADD, SUBTRACT, MULTIPLY -> narrowToJavaType(operation, type);
            case DIVIDE -> narrowToJavaType(javac.isIntegral(type)
                    ? new TruncatingDivide(operation.left(), operation.right(), operation.position())
                    : operation, type);
            case REMAINDER -> javac.isIntegral(type)
                    ? new IntegralRemainder(operation.left(), operation.right(), operation.position())
                    : operation;
            default -> operation;
        };
    }

    private static Expression narrowToJavaType(Expression result, TypeMirror type) {
        return switch (type.getKind()) {
            case INT -> new ArithmeticResult(NumericType.INT, result);
            case SHORT -> new ArithmeticResult(NumericType.SHORT, result);
            case BYTE -> new ArithmeticResult(NumericType.BYTE, result);
            case FLOAT -> new ArithmeticResult(NumericType.FLOAT, result);
            default -> result;
        };
    }

    private boolean canWrite(ExpressionTree target, Scope scope) {
        return scope.inHandler() || scope.inMethod() && isLocal(target, scope.at(target));
    }

    private boolean isLocal(ExpressionTree target, Scope scope) {
        return target instanceof ParenthesizedTree parenthesized
                ? isLocal(parenthesized.getExpression(), scope.at(parenthesized.getExpression()))
                : javac.elementOf(scope) instanceof VariableElement variable && variable.getKind() != ElementKind.FIELD;
    }

    private Expression lowerAssignmentTarget(Tree variable, Scope scope) {
        var variableScope = scope.at(variable);
        var lowered = lower(variable, variableScope);

        return requireAssignable(lowered, variableScope).orElse(lowered);
    }
    
    private Expression mutate(Expression operand, UnaryOperator operator, Scope operandScope, Scope unaryScope) {
        return requireAssignable(operand, operandScope)
            .orElseGet(() -> narrowToJavaType(
                    new UnaryExpression(operator, nulls.unboxed(operand, operandScope), javac.positionOf(unaryScope.path())),
                    javac.unboxed(javac.typeOf(unaryScope))
            ));
    }

    private Optional<Expression> requireAssignable(Expression expression, Scope scope) {
        if (expression instanceof VariableExpression variable && isProp(variable))
            return Optional.of(diagnostics.error(scope.path(), ErrorCode.VALUE_PROP_ASSIGNED, javac.nameOf(scope)));

        return Optional.empty();
    }

    private Expression memberAccess(MemberSelectTree tree, Scope scope) {
        var target = lower(tree.getExpression(), scope);
        if (target.isError()) return Expression.ERROR;

        return new MemberExpression(tree.getIdentifier().toString(), nulls.checked(target, scope.at(tree.getExpression())),
                javac.positionOf(scope.path()));
    }

    private static Optional<BinaryOperator> compoundOperatorKind(CompoundAssignmentTree node) {
        return Optional.ofNullable(switch (node.getKind()) {
            case PLUS_ASSIGNMENT -> BinaryOperator.ADD;
            case MINUS_ASSIGNMENT -> BinaryOperator.SUBTRACT;
            case DIVIDE_ASSIGNMENT -> BinaryOperator.DIVIDE;
            case MULTIPLY_ASSIGNMENT -> BinaryOperator.MULTIPLY;
            case REMAINDER_ASSIGNMENT -> BinaryOperator.REMAINDER;
            default -> null;
        });
    }

    private static Optional<BinaryOperator> operatorKindOf(Tree.Kind kind) {
        return Optional.ofNullable(switch (kind) {
            case PLUS -> BinaryOperator.ADD;
            case MINUS -> BinaryOperator.SUBTRACT;
            case DIVIDE -> BinaryOperator.DIVIDE;
            case MULTIPLY -> BinaryOperator.MULTIPLY;
            case REMAINDER -> BinaryOperator.REMAINDER;
            case CONDITIONAL_OR -> BinaryOperator.OR;
            case CONDITIONAL_AND -> BinaryOperator.AND;
            case EQUAL_TO -> BinaryOperator.EQUAL;
            case NOT_EQUAL_TO -> BinaryOperator.NOT_EQUAL;
            case LESS_THAN -> BinaryOperator.LESS;
            case GREATER_THAN -> BinaryOperator.GREATER;
            case GREATER_THAN_EQUAL -> BinaryOperator.GREATER_EQUAL;
            case LESS_THAN_EQUAL -> BinaryOperator.LESS_EQUAL;
            default -> null;
        });
    }

    private boolean unboxesOperands(BinaryTree tree, Scope scope) {
        return switch (tree.getKind()) {
            case PLUS -> !javac.isString(javac.typeOf(scope));
            case EQUAL_TO, NOT_EQUAL_TO -> isPrimitive(tree.getLeftOperand(), scope) || isPrimitive(tree.getRightOperand(), scope);
            default -> true;
        };
    }

    private static boolean isExactFloat(Expression value) {
        return value instanceof LiteralExpression literal
               && literal.value() instanceof Number number
               && (long) number.floatValue() == number.longValue();
    }

    private boolean isPrimitive(Tree operand, Scope scope) {
        return javac.typeOf(scope.at(operand)).getKind().isPrimitive();
    }

    private boolean isReferenceComparison(TypeMirror left, TypeMirror right) {
        return isReference(left) && isReference(right) && !javac.isEnum(left);
    }

    private static boolean isReference(TypeMirror type) {
        return !type.getKind().isPrimitive() && type.getKind() != TypeKind.NULL;
    }

    private static boolean isEquality(BinaryOperator kind) {
        return kind == BinaryOperator.EQUAL || kind == BinaryOperator.NOT_EQUAL;
    }

    private static boolean isStep(UnaryTree tree) {
        return switch (tree.getKind()) {
            case PREFIX_INCREMENT, PREFIX_DECREMENT, POSTFIX_INCREMENT, POSTFIX_DECREMENT -> true;
            default -> false;
        };
    }

    private boolean isCatchParameter(Scope scope) {
        return javac.elementOf(scope) instanceof VariableElement variable
               && variable.getKind() == ElementKind.EXCEPTION_PARAMETER;
    }

    private boolean isCallbackMethod(ExecutableElement method, Scope receiver) {
        return method.getModifiers().contains(Modifier.ABSTRACT)
                && (method.getReturnType().getKind() == TypeKind.VOID || isFunctionOfAField(method, receiver));
    }

    private static boolean isWidgetMethod(ExecutableElement method) {
        return method.getEnclosingElement().getKind() == ElementKind.INTERFACE && !method.getModifiers().contains(Modifier.STATIC);
    }

    private boolean isFunctionOfAField(ExecutableElement method, Scope receiver) {
        return javac.variableOf(receiver)
                .filter(it -> it.getKind() == ElementKind.FIELD)
                .flatMap(it -> javac.typeOf(it.asType()))
                .flatMap(javac::singleAbstractMethod)
                .filter(method::equals)
                .isPresent();
    }

    private boolean isTextConcat(BinaryOperator kind, Scope scope) {
        return kind == BinaryOperator.ADD && javac.isString(javac.typeOf(scope));
    }

    private boolean isTypeQualified(MemberSelectTree tree, Scope scope) {
        return javac.elementOf(scope.advance(tree.getExpression())) instanceof TypeElement;
    }

    private static boolean isProp(VariableExpression variable) {
        return variable.kind() == VariableKind.PROP || variable.kind() == VariableKind.REACTIVE_PROP;
    }

    private static boolean isThisFieldAccess(MemberSelectTree node, VariableElement field) {
        return Javac.isThis(node.getExpression()) && field.getKind() == ElementKind.FIELD;
    }

    private boolean isServerValue(Tree tree, Scope scope) {
        if (scope.dependencies().isEmpty()) return false;

        var browser = switch (tree) {
            case IdentifierTree ignored -> true;
            case LambdaExpressionTree ignored -> true;
            case MemberReferenceTree ignored -> true;
            case AssignmentTree ignored -> true;
            case CompoundAssignmentTree ignored -> true;
            case MethodInvocationTree invocation -> isBrowserCall(invocation, scope.at(invocation));
            case ExpressionTree ignored -> false;
            default -> true;
        };

        return !browser && Uses.any(javac, scope.dependencies(), scope.advance(tree));
    }

}
