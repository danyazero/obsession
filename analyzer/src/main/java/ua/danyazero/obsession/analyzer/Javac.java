package ua.danyazero.obsession.analyzer;

import com.sun.source.tree.*;
import com.sun.source.util.TreePath;
import com.sun.source.util.Trees;

import ua.danyazero.obsession.blueprint.Position;
import ua.danyazero.obsession.blueprint.type.PrimitiveKind;
import ua.danyazero.obsession.blueprint.type.TypeRef;
import ua.danyazero.obsession.blueprint.type.WildcardBound;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.lang.model.element.*;
import javax.lang.model.type.*;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;

public class Javac {
    private static final String REF = "ua.danyazero.obsession.api.list.Ref";
    private static final String HTML_ELEMENT = "ua.danyazero.obsession.api.dom.HTMLElement";
    private static final String WIDGET_REF = "ua.danyazero.obsession.api.js.WidgetRef";

    private final Trees trees;
    private final Types types;
    private final Elements elements;

    public Javac(Trees trees, Types types, Elements elements) {
        this.trees = trees;
        this.types = types;
        this.elements = elements;
    }

    public TypeMirror typeOf(Scope scope) {
        return trees.getTypeMirror(scope.path());
    }

    public TypeMirror expressionTypeOf(TreePath path) {
        return trees.getTypeMirror(path);
    }

    public PackageElement packageOf(Element element) {
        return elements.getPackageOf(element);
    }

    public Optional<TypeElement> typeOf(TreePath path) {
        if (elementOf(path) instanceof TypeElement type) return Optional.of(type);

        return Optional.empty();
    }
    
    private Optional<TypeElement> typeOf(String name) {
        return Optional.ofNullable(elements.getTypeElement(name));
    }

    public Optional<TypeElement> typeOf(TypeMirror type) {
        if (types.asElement(type) instanceof TypeElement element) return Optional.of(element);

        return Optional.empty();
    }

    public String fileOf(Element element) {
        var path = pathOf(element);
        if (path == null) throw new IllegalStateException("An analyzed element has no source file: " + element);

        return path.getCompilationUnit().getSourceFile().getName();
    }

    public Name nameOf(Scope scope) {
        return trees.getElement(scope.path()).getSimpleName();
    }

    public String erasedName(TypeMirror type) {
        return types.erasure(type).toString();
    }

    public Element elementOf(Scope scope) {
        return elementOf(scope.path());
    }

    public Optional<VariableElement> variableOf(Scope at) {
        return variableOf(at.path());
    }

    public Optional<VariableElement> variableOf(TreePath path) {
        return switch (elementOf(path)) {
            case VariableElement variable -> Optional.of(variable);
            case ExecutableElement method when isOwnAccessor(path.getLeaf(), method) -> Optional.of(fieldOf(method));
            case null, default -> Optional.empty();
        };
    }

    public boolean isDeclaredAccessor(ExecutableElement method) {
        return isRecordAccessor(method) && pathOf(method) != null;
    }

    public Element elementOf(TreePath path) {
        return trees.getElement(path);
    }

    public List<ExecutableElement> methodsOf(TypeMirror type, Name name) {
        return typeOf(type).stream()
                .flatMap(it -> ElementFilter.methodsIn(elements.getAllMembers(it)).stream())
                .filter(it -> it.getSimpleName().equals(name))
                .toList();
    }

    public List<ExecutableElement> objectMethodsOf(TypeElement type) {
        return ElementFilter.methodsIn(elements.getAllMembers(type)).stream()
                .filter(it -> it.getEnclosingElement().getKind() == ElementKind.INTERFACE)
                .filter(it -> !it.getModifiers().contains(Modifier.STATIC) && !it.getModifiers().contains(Modifier.PRIVATE))
                .toList();
    }

    public boolean isOverload(TypeElement type, ExecutableElement method, ExecutableElement other) {
        if (!method.getSimpleName().equals(other.getSimpleName())) return false;
        if (!(
                memberTypeOf(type.asType(), method) instanceof ExecutableType signature
                && memberTypeOf(type.asType(), other) instanceof ExecutableType otherSignature
        )) {
            return false;
        }

        return !types.isSubsignature(signature, otherSignature) && !types.isSubsignature(otherSignature, signature);
    }

    public ExecutableElement methodOf(Scope scope) {
        if (elementOf(scope) instanceof ExecutableElement method) return method;

        throw new IllegalStateException("A compiled call resolves to no method: " + scope.path().getLeaf());
    }

    public TypeMirror returnTypeAt(TreePath path) {
        for (var at = path; at != null; at = at.getParentPath()) {
            if (at.getLeaf() instanceof LambdaExpressionTree) return returnTypeOf(expressionTypeOf(at));
            if (at.getLeaf() instanceof MethodTree && elementOf(at) instanceof ExecutableElement method) return method.getReturnType();
        }

        throw new IllegalStateException("A return statement is outside a method: " + path.getLeaf());
    }

    public TypeMirror returnTypeOf(TypeMirror function) {
        return typeOf(function)
                .flatMap(this::singleAbstractMethod)
                .map(ExecutableElement::getReturnType)
                .orElseThrow(() -> new IllegalStateException("The type is not a functional interface: " + function));
    }

    public TreePath declarationOf(ExecutableElement method) {
        var declaration = pathOf(method);
        if (declaration != null && declaration.getLeaf() instanceof MethodTree) return declaration;

        throw new IllegalStateException("A method of the analyzed class has no declaration: " + method);
    }

    public BlockTree bodyOf(TreePath declaration) {
        if (declaration.getLeaf() instanceof MethodTree method && method.getBody() instanceof BlockTree body) return body;

        throw new IllegalStateException("A method of the analyzed class has no body: " + declaration.getLeaf());
    }

    public long offsetOf(TreePath path) {
        return trees.getSourcePositions().getStartPosition(path.getCompilationUnit(), path.getLeaf());
    }

    public long endOffsetOf(TreePath path) {
        return trees.getSourcePositions().getEndPosition(path.getCompilationUnit(), path.getLeaf());
    }

    public String sourceOf(TreePath path) {
        try {
            return path.getCompilationUnit().getSourceFile().getCharContent(true).toString();
        } catch (IOException e) {
            throw new UncheckedIOException("The source of " + path.getCompilationUnit().getSourceFile().getName() + " cannot be read", e);
        }
    }

    public Position positionOf(TreePath path) {
        var unit = path.getCompilationUnit();
        var offset = offsetOf(path);
        if (offset == Diagnostic.NOPOS) return Position.NONE;

        var position = unit.getLineMap();

        return new Position(position.getLineNumber(offset), position.getColumnNumber(offset));
    }

    public TreePath pathOf(Element element) {
        return trees.getPath(element);
    }

    public TypeRef typeRefOf(TypeMirror type) {
        return switch (type) {
            case PrimitiveType primitive -> new TypeRef.Primitive(PrimitiveKind.valueOf(primitive.getKind().name()));
            case IntersectionType intersection -> erasedRefOf(intersection);
            case DeclaredType declared -> declaredRef(declared);
            case NullType ignored -> new TypeRef.Null();
            case ArrayType array -> new TypeRef.Array(typeRefOf(array.getComponentType()));
            case WildcardType wildcard -> wildcardRef(wildcard);
            case TypeVariable variable -> erasedRefOf(variable);
            default -> throw new IllegalArgumentException("The type " + type + " is not the type of a value");
        };
    }

    public TypeRef erasedRefOf(TypeMirror type) {
        return typeRefOf(types.erasure(type));
    }

    public String printedName(TypeMirror type) {
        return switch (type.getKind()) {
            case VOID, NONE, UNION, EXECUTABLE, PACKAGE, MODULE, OTHER -> type.getKind().toString().toLowerCase(Locale.ROOT);
            default -> typeRefOf(type).text();
        };
    }

    private TypeRef declaredRef(DeclaredType type) {
        if (!(type.asElement() instanceof TypeElement element))
            throw new IllegalStateException("A declared type has no type element: " + type);

        var packageName = packageOf(element).getQualifiedName().toString();
        var qualifiedName = element.getQualifiedName().toString();
        var name = packageName.isEmpty() || qualifiedName.isEmpty() ? qualifiedName : qualifiedName.substring(packageName.length() + 1);

        return new TypeRef.Declared(packageName, name, type.getTypeArguments().stream().map(this::typeRefOf).toList());
    }

    private TypeRef wildcardRef(WildcardType type) {
        if (type.getSuperBound() != null) return new TypeRef.Wildcard(WildcardBound.SUPER, typeRefOf(type.getSuperBound()));

        return new TypeRef.Wildcard(WildcardBound.EXTENDS, type.getExtendsBound() == null ? TypeRef.OBJECT : typeRefOf(type.getExtendsBound()));
    }

    public boolean isComponent(TypeMirror type) {
        return isAssignable(type, "ua.danyazero.obsession.api.component.Component");
    }

    public boolean isReactiveComponent(TypeMirror type) {
        return isAssignable(type, "ua.danyazero.obsession.api.component.ReactiveComponent");
    }

    public boolean isHeadComponent(TypeMirror type) {
        return isAssignable(type, "ua.danyazero.obsession.api.component.HeadComponent");
    }

    public boolean isHeadView(TypeMirror type) {
        return isAssignable(type, "ua.danyazero.obsession.api.view.HeadView");
    }

    public String binaryName(TypeMirror type) {
        return typeOf(type)
                .map(it -> elements.getBinaryName(it).toString())
                .orElseThrow(() -> new IllegalArgumentException("The type " + type + " is not a class"));
    }

    public boolean isAssignable(TypeMirror type, String supertypeName) {
        if (type.getKind() == TypeKind.ERROR) return false;

        return typeOf(supertypeName)
                .filter(it -> types.isAssignable(types.erasure(type), types.erasure(it.asType())))
                .isPresent();
    }

    public boolean isIntegral(TypeMirror type) {
        return switch (unboxed(type).getKind()) {
            case INT, LONG, SHORT, BYTE -> true;
            default -> false;
        };
    }

    public TypeMirror promoted(TypeMirror left, TypeMirror right) {
        var kinds = EnumSet.of(unboxed(left).getKind(), unboxed(right).getKind());
        if (kinds.contains(TypeKind.DOUBLE)) return types.getPrimitiveType(TypeKind.DOUBLE);
        if (kinds.contains(TypeKind.FLOAT)) return types.getPrimitiveType(TypeKind.FLOAT);
        if (kinds.contains(TypeKind.LONG)) return types.getPrimitiveType(TypeKind.LONG);

        return types.getPrimitiveType(TypeKind.INT);
    }

    public boolean isResolved(Scope scope) {
        var type = typeOf(scope);

        return type != null && type.getKind() != TypeKind.ERROR;
    }

    public boolean isString(Scope scope) {
        var type = typeOf(scope);

        return type != null && isString(type);
    }

    public boolean isFloating(TypeMirror type) {
        return switch (unboxed(type).getKind()) {
            case DOUBLE, FLOAT -> true;
            default -> false;
        };
    }

    public boolean isString(TypeMirror type) {
        return types.isSameType(type, elements.getTypeElement("java.lang.String").asType());
    }

    public boolean isKeyword(TypeMirror type) {
        return isAssignable(type, "ua.danyazero.obsession.api.style.Keyword");
    }

    public boolean isEvent(TypeMirror type) {
        var event = elements.getTypeElement("ua.danyazero.obsession.api.Event").asType();

        return types.isSameType(types.erasure(type), types.erasure(event));
    }
    
	public boolean isGroup(TypeMirror type) {
	    var group = elements.getTypeElement("ua.danyazero.obsession.api.style.Group").asType();
					
		return types.isSameType(type, group);
	}

    public Optional<ExecutableElement> singleAbstractMethod(TypeElement type) {
        if (type.getKind() != ElementKind.INTERFACE) return Optional.empty();

        var abstractMethods = ElementFilter.methodsIn(elements.getAllMembers(type)).stream()
                .filter(it -> it.getModifiers().contains(Modifier.ABSTRACT))
                .filter(it -> !overridesObjectMethod(it))
                .toList();

        return abstractMethods.size() == 1 
            ? Optional.of(abstractMethods.getFirst()) 
            : Optional.empty();
    }

    private boolean overridesObjectMethod(ExecutableElement method) {
        var name = method.getSimpleName().toString();
        var parameterCount = method.getParameters().size();

        return (name.equals("equals") && parameterCount == 1)
            || (name.equals("hashCode") && parameterCount == 0)
            || (name.equals("toString") && parameterCount == 0);
    }

    public TypeMirror boxed(TypeMirror type) {
        return type instanceof PrimitiveType primitive ? types.boxedClass(primitive).asType() : type;
    }

    public boolean isBoxed(TypeMirror type) {
        return type.getKind() == TypeKind.DECLARED && unboxed(type).getKind().isPrimitive();
    }

    public boolean isEnum(TypeMirror type) {
        return typeOf(type).filter(it -> it.getKind() == ElementKind.ENUM).isPresent();
    }

    public TypeMirror unboxed(TypeMirror type) {
        try {
            return type.getKind() == TypeKind.DECLARED ? types.unboxedType(type) : type;
        } catch (IllegalArgumentException notBoxed) {
            return type;
        }
    }
    
    public static boolean hasField(TypeElement owner, String name) {
        return ElementFilter.fieldsIn(owner.getEnclosedElements()).stream()
                .anyMatch(it -> it.getSimpleName().contentEquals(name));
    }

    public static boolean isPublic(Element element) {
        if (!element.getModifiers().contains(Modifier.PUBLIC)) return false;

        return !(element.getEnclosingElement() instanceof TypeElement owner) || isPublic(owner);
    }

    public static boolean isOverloaded(ExecutableElement method) {
        return ElementFilter.methodsIn(method.getEnclosingElement().getEnclosedElements()).stream()
                .filter(it -> it.getSimpleName().contentEquals(method.getSimpleName()))
                .count() > 1;
    }

    public static boolean isThis(Tree tree) {
        return tree instanceof IdentifierTree identifier && identifier.getName().contentEquals("this");
    }

	public boolean isText(TypeMirror type) {
    	return isAssignable(type, "ua.danyazero.obsession.api.Text");
	}

    public boolean isList(TypeMirror type) {
        var list = elements.getTypeElement("java.util.List").asType();

        return types.isSameType(types.erasure(type), types.erasure(list));
    }

    public boolean isReactiveList(TypeMirror type) {
        return isAssignable(type, "ua.danyazero.obsession.api.list.ReactiveList");
    }

    public boolean isReactiveEach(TypeMirror type) {
        return isAssignable(type, "ua.danyazero.obsession.api.list.ReactiveEach");
    }

    public boolean isEachItem(VariableElement variable) {
        return lambdaOf(variable)
                .filter(lambda -> lambda.getParentPath().getLeaf() instanceof MethodInvocationTree call
                                  && call.getArguments().getLast() == lambda.getLeaf())
                .map(lambda -> elementOf(lambda.getParentPath()))
                .filter(method -> method instanceof ExecutableElement each && isEach(each))
                .isPresent();
    }

    public boolean isListItem(VariableElement variable) {
        return lambdaOf(variable)
                .filter(lambda -> lambda.getParentPath().getLeaf() instanceof MethodInvocationTree)
                .map(lambda -> elementOf(lambda.getParentPath()))
                .filter(method -> method.getEnclosingElement() instanceof TypeElement owner
                                  && owner.getQualifiedName().contentEquals("ua.danyazero.obsession.api.list.ReactiveList"))
                .isPresent();
    }

    public boolean isDomElement(TypeMirror type) {
        return isAssignable(type, "ua.danyazero.obsession.api.dom.HTMLElement");
    }

    public boolean isWidget(TypeMirror type) {
        return typeOf(type).filter(it -> it.getKind() == ElementKind.INTERFACE).isPresent()
               && isAssignable(type, "ua.danyazero.obsession.api.js.Widget");
    }

    public boolean isWidgetRef(TypeMirror type) {
        return isAssignable(type, WIDGET_REF);
    }

    public boolean isWidgetRead(Element element) {
        return element instanceof ExecutableElement method
               && method.getSimpleName().contentEquals("get")
               && method.getEnclosingElement() instanceof TypeElement owner
               && owner.getQualifiedName().contentEquals(WIDGET_REF);
    }

    public boolean isElementMethod(ExecutableElement method) {
        return isAssignable(method.getEnclosingElement().asType(), HTML_ELEMENT);
    }

    public boolean isEventTarget(VariableElement variable) {
        return variable.getKind() == ElementKind.FIELD
               && variable.getSimpleName().contentEquals("target")
               && isEvent(variable.getEnclosingElement().asType());
    }

    private Optional<TreePath> lambdaOf(VariableElement variable) {
        if (variable.getKind() != ElementKind.PARAMETER) return Optional.empty();

        var path = pathOf(variable);

        return path != null && path.getParentPath().getLeaf() instanceof LambdaExpressionTree
                ? Optional.of(path.getParentPath())
                : Optional.empty();
    }

    public boolean isEach(ExecutableElement method) {
        return method.getSimpleName().contentEquals("each")
                && method.getEnclosingElement() instanceof TypeElement owner
                && isReactiveList(owner.asType());
    }

    public boolean isHeadOf(ExecutableElement method) {
        return method.getSimpleName().contentEquals("headOf")
                && method.getEnclosingElement() instanceof TypeElement owner
                && owner.getQualifiedName().contentEquals("ua.danyazero.obsession.api.elements.HeadElements");
    }

    public boolean isEmpty(ExecutableElement method) {
        return method.getSimpleName().contentEquals("empty")
                && method.getEnclosingElement() instanceof TypeElement owner
                && isReactiveEach(owner.asType());
    }

    public boolean isQuery(TypeMirror type) {
        return isAssignable(type, "ua.danyazero.obsession.api.query.Query");
    }

    public boolean isRef(TypeMirror type) {
        return isAssignable(type, REF);
    }

    public boolean isListOf(ExecutableElement method) {
        return method.getSimpleName().contentEquals("of")
                && method.getModifiers().contains(Modifier.STATIC)
                && method.getEnclosingElement() instanceof TypeElement owner
                && owner.getQualifiedName().contentEquals("ua.danyazero.obsession.api.list.ReactiveList");
    }

    public boolean isSortable(TypeMirror type) {
        return isPrimitiveOrString(type) || isTime(type);
    }

    public boolean isTime(TypeMirror type) {
        return isAssignable(type, "java.time.LocalDate")
               || isAssignable(type, "java.time.LocalTime")
               || isAssignable(type, "java.time.LocalDateTime")
               || isAssignable(type, "java.time.Instant");
    }

    public boolean isLocalValue(TypeMirror type) {
        return isPrimitiveOrString(type)
               || typeOf(type)
                       .map(it -> it.getKind() == ElementKind.ENUM || it.getKind() == ElementKind.RECORD)
                       .orElse(false);
    }

    public boolean isPrimitiveOrString(TypeMirror type) {
        return unboxed(type).getKind().isPrimitive() || isString(type);
    }

    public boolean hasSameTextInBrowser(TypeMirror type) {
        if (type.getKind() == TypeKind.NULL || isPrimitiveOrString(type)) return true;

        return typeOf(type)
                .filter(it -> it.getKind() == ElementKind.ENUM)
                .filter(this::keepsTheTextOfEnum)
                .isPresent();
    }

    private boolean keepsTheTextOfEnum(TypeElement type) {
        return ElementFilter.methodsIn(elements.getAllMembers(type)).stream()
                .filter(it -> it.getSimpleName().contentEquals("toString") && it.getParameters().isEmpty())
                .allMatch(it -> it.getEnclosingElement() instanceof TypeElement owner
                        && owner.getQualifiedName().contentEquals("java.lang.Enum"));
    }

    public boolean isRecordAccessor(ExecutableElement method) {
        return method.getParameters().isEmpty()
                && !method.getModifiers().contains(Modifier.STATIC)
                && method.getEnclosingElement() instanceof TypeElement owner
                && owner.getKind() == ElementKind.RECORD
                && owner.getRecordComponents().stream()
                       .anyMatch(it -> it.getSimpleName().contentEquals(method.getSimpleName()));
    }

    public boolean isCanonicalConstructor(ExecutableElement constructor) {
        if (
                !(constructor.getEnclosingElement() instanceof TypeElement owner)
                || owner.getKind() != ElementKind.RECORD
        ) {
            return false;
        }

        var components = owner.getRecordComponents();
        var parameters = constructor.getParameters();
        if (components.size() != parameters.size()) return false;

        for (int i = 0; i < components.size(); i++) {
            if (!(types.isSameType(
                    components.get(i).asType(),
                    parameters.get(i).asType()
            ))) {
                return false;
            }
        }

        return true;
    }

    public TypeMirror fieldTypeOf(ExecutableElement accessor, TypeMirror ref) {
        if (
                ref instanceof DeclaredType declaredType
                && declaredType.getTypeArguments().size() == 1
                && declaredType.getTypeArguments().getFirst() instanceof DeclaredType item
                && types.isSameType(types.erasure(item), types.erasure(accessor.getEnclosingElement().asType()))
                && types.asMemberOf(item, accessor) instanceof ExecutableType fieldType
        ) {
            return fieldType.getReturnType();
        }

        return types.erasure(accessor.getReturnType());
    }

    public boolean isSameType(TypeMirror type, TypeMirror other) {
        return types.isSameType(type, other);
    }

    public TypeMirror memberTypeOf(TypeMirror owner, Element member) {
        return owner instanceof DeclaredType declared ? types.asMemberOf(declared, member) : member.asType();
    }

    public boolean isAssignable(TypeMirror value, TypeMirror target) {
        if (target.getKind().isPrimitive() && !value.getKind().isPrimitive()) return false;

        return types.isAssignable(value, target);
    }

    public boolean isElement(TypeMirror type) {
        return isAssignable(type, "ua.danyazero.obsession.api.view.Element");
    }


    private boolean isOwnAccessor(Tree tree, ExecutableElement method) {
        return tree instanceof MethodInvocationTree call
               && (call.getMethodSelect() instanceof IdentifierTree
                   || call.getMethodSelect() instanceof MemberSelectTree select && isThis(select.getExpression()))
               && isRecordAccessor(method);
    }

    private static VariableElement fieldOf(ExecutableElement accessor) {
        return ElementFilter.fieldsIn(accessor.getEnclosingElement().getEnclosedElements()).stream()
                .filter(it -> it.getSimpleName().contentEquals(accessor.getSimpleName()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("A record accessor has no field: " + accessor));
    }
}
