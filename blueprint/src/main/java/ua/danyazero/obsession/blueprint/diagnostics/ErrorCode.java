package ua.danyazero.obsession.blueprint.diagnostics;

public enum ErrorCode {
    VALUE_UNSUPPORTED(
            "%s cannot be written where a value is expected. A value may be a literal, a field or local read, "
            + "an enum constant, a ternary, a record accessor, or a call from the supported set."),

    VALUE_NEW_UNSUPPORTED(
            "%s cannot be created where a value is expected. Only a record can be created in a component, with "
            + "the constructor that takes all of its components, such as new TaskData(0, draft, Status.OPEN). "
            + "It is compiled to a JavaScript object with the same fields, so no constructor runs in the browser."),

    VALUE_OPERATOR_UNSUPPORTED(
            "The '%s' kind is outside the subset of Java that a component may contain. A component's code is "
            + "compiled to Java and to JavaScript from the same source, and JavaScript coerces the operands of a "
            + "bitwise or shift kind to a signed 32-bit integer, so over a 'long' the two would disagree. "
            + "Rewrite the expression without it."),

    VALUE_LITERAL_UNSUPPORTED(
            "A literal of type '%s' is outside the subset of Java a component may contain. A literal may be a "
            + "String, an int, a long, a float, a double, a boolean, or null."),

    VALUE_CAST_UNSUPPORTED(
            "'%s' is outside the subset of Java that a component may contain. The browser has only one type of "
            + "number, so Obsession writes each cast again in JavaScript, with the same result as in Java. A component "
            + "may cast only to byte, short, int, long, float or double, and only a number of these types or its wrapper, "
            + "such as an Integer. Use one of these types in place of char, and do not cast an object."),

    VALUE_TEXT_OBJECT(
            "'%s' has the type '%s', so it cannot be written as text. Java writes an object with its toString() "
            + "method, and the browser does not have this method, so the page would show a different text. "
            + "Write as text only a String, a number, a boolean, or a constant of an enum without its own toString()."),

    VALUE_STANDARD_CALL_UNSUPPORTED(
            "Method '%s' of '%s' is outside the subset of Java that a component may contain. The browser does not "
            + "have the methods of Java, so Obsession writes each supported method again in JavaScript, with the "
            + "same result as in Java. The supported methods of this type are: %s."),

    VALUE_REFERENCE_COMPARISON(
            "'%s' compares two values of the type '%s' with == or !=. Java then tells if the two values are the "
            + "same object, and the browser compares the values, so the page can show a different result. Compare a "
            + "String, an Integer, a Long, a Double or a Boolean with equals: a.equals(b), or a != null && "
            + "a.equals(b) if 'a' can be null. Compare two records by their components."),

    VALUE_EQUALS_TYPE_MISMATCH(
            "'%s' compares a '%s' with a '%s'. A component compares only values of the same type, because Java and "
            + "the browser compare values of different types in different ways. Make the two values the same type."),

    VALUE_STATIC_FIELD_NOT_CONSTANT(
            "Static field '%s' cannot be read here. A component's code is compiled, not executed, and the browser gets "
            + "the value of a static field one time. So the field must be final, and its type must be a type that can go "
            + "to the browser: a String, a primitive or its wrapper, an enum, a local date or time, an Instant, or a "
            + "record or a list of these types."),

    VALUE_CONSTANT_NOT_PUBLIC(
            "Static field '%s' cannot be read here, because the field or its class %s is not public. The page reads "
            + "the field when the application starts, and the page can be in a different package. Make the field and "
            + "its class public."),

    VALUE_PROP_ASSIGNED(
            "Prop '%s' cannot be assigned: it belongs to the parent, and the component only reads it. To change "
            + "the value of the parent, mark the field @Bound. To keep a value of its own, make it a @State field "
            + "seeded from the constructor."),

    VALUE_REF_BARE(
            "'%s' is a Ref, and a Ref is not a value by itself. Read it with get(), index(), isFirst() "
            + "or isLast(), or pass it to a component whose constructor takes a Ref."),

    VALUE_REF_SOURCE_UNSUPPORTED(
            "%s cannot be used as a Ref here. A Ref is named where it was given: the parameter of each(...), "
            + "or a field of the component that its constructor sets, written as 'task' or 'this.task'."),

    VALUE_REF_ACTION_OUTSIDE_HANDLER(
            "'%s' changes the item, so it can only be called from an event handler. render() is compiled into "
            + "the page and runs again whenever a value changes, so an action there would repeat. Call it from "
            + "onClick(...) or another handler."),

    VALUE_CALLBACK_CALL_OUTSIDE_HANDLER(
            "'%s' calls a callback of the parent, so it can only be called from an event handler. render() is "
            + "compiled into the page and runs again whenever a value changes, so a call there would repeat. "
            + "Call it from onClick(...) or another handler. To show a value of the parent, pass the value and not a "
            + "function."),

    VALUE_WRITE_OUTSIDE_HANDLER(
            "'%s' changes a value, so it can only be in an event handler. render() is compiled into the page and "
            + "runs again whenever a value changes, so the change would repeat. To show another value, read it, "
            + "for example 'count + 1'. To start with another value, give it in the declaration of the field or in a "
            + "@Load method. To change the value, do it in onClick(...) or another handler."),

    VALUE_METHOD_CALL_MISPLACED(
            "'%s' is a method of the component, and it is called where the component does not exist yet. Call it in "
            + "render(), in a @Head method, in enabled(...) of a query or in an event handler."),

    VALUE_METHOD_PRIVATE(
            "'%s' is private, and render() calls it. The renderer is a generated class in the package of the "
            + "component, and it calls the method directly, without reflection. Remove 'private'."),

    VALUE_FUNCTION_NOT_PUBLIC(
            "'%s' or its class is not public, so the renderer cannot call the method. The renderer can be in a "
            + "different package, because a page contains the markup of its components. Make the method and its class "
            + "public."),

    VALUE_METHOD_OF_LIBRARY(
            "'%s' is a method of a library. The browser gets the code of a method from its source, and only the "
            + "sources of this module are available. Write the method in this module, or calculate the value in a "
            + "@Load method."),

    VALUE_METHOD_RESULT(
            "'%s' returns %s, and render() cannot use this result. A method that render() calls returns a primitive "
            + "value, a String, an enum constant or a record. To share markup, make a component."),

    VALUE_METHOD_VARARGS(
            "'%s' has a variable number of arguments, and render() cannot call it. Give the method a fixed number of "
            + "parameters."),

    VALUE_METHOD_OVERLOADED(
            "'%s' is overloaded, and render() calls it. The browser has one function for each name. Give each overload "
            + "its own name."),

    VALUE_METHOD_STATUS(
            "'%s(...)' is in a method that render() calls. The server runs this method as it is, and it has no "
            + "status of a handler or a query. Read the status in render() and give it to the method as an argument."),

    VALUE_METHOD_OF_HEAD_COMPONENT(
            "'%s' is a method of a HeadComponent, and render() cannot call it. The page contains the markup of a "
            + "HeadComponent, but it does not make the component. Write the expression in render()."),

    VALUE_LOADER_CALLED(
            "'%s' is a loader, and only the renderer calls a loader: one time, before it reads a field. Put the "
            + "shared code into a method without @Load and call that method."),

    VALUE_REF_ACTION_STATIC(
            "'%s' changes the item of a Ref, but '%s' is a static component. A static component is rendered once on "
            + "the server, so its Ref can only be read. Make the component a ReactiveComponent to change the item."),

    VALUE_REF_FIELD_UNSUPPORTED(
            "%s does not name a field of the item. The field to set must be a component of the record, written "
            + "TaskData::data or t -> t.data(), because the change is sent by the name of the field."),

    VALUE_REF_FIELD_TYPE_MISMATCH(
            "Field '%s' is of type '%s', and the value set is of type '%s'. Javac accepts any value in set(...), "
            + "because it infers a type that fits both, so the mismatch would only show in the browser. "
            + "Pass a value of the type of the field."),

    VALUE_REF_EDIT_UNSUPPORTED(
            "%s is not an edit the compiler can read. An edit is written as one chain that starts at the Ref "
            + "and ends with save() or value(): task.edit().with(TaskData::data, text).save(). It cannot be "
            + "kept in a variable, and save() needs at least one with(...)."),

    VALUE_STATUS_NOT_A_METHOD(
            "%s is not a method of this component. A status function reads the status of a handler, written as "
            + "this::name. A lambda has no name, so the browser keeps no status for it. Move the lambda into a "
            + "method and pass this::name to the element and to the status function."),

    VALUE_STATUS_NOT_A_HANDLER(
            "Method '%1$s' is not a handler of this component, so it has no status. A method has a status when "
            + "the component passes this::%1$s to an element or a component where a handler of api.action is "
            + "expected, such as onClick(this::%1$s). A status function itself does not make it a handler."),

    VALUE_STATUS_WITHOUT_RUN(
            "Method '%1$s' has no run on the server, so its status never changes: isPending(this::%1$s) is always "
            + "false, and errorOf(this::%1$s) is always null. A handler sends a request when the component passes "
            + "it as a server handler and its body uses a dependency."),

    VALUE_STATUS_TYPE_NOT_LITERAL(
            "%s is not a class literal. failedWith and detailsOf take the type of the exception as a class "
            + "literal, such as LimitException.class, because the compiler writes the name of the class into "
            + "the page."),

    VALUE_LIST_PREDICATE_UNSUPPORTED(
            "%s cannot be the condition of where(...), count(...) or removeIf(...). The condition must be a lambda with one parameter and "
            + "an expression, such as t -> t.status() == filter, because it is compiled to JavaScript and "
            + "runs in the browser for every item."),

    VALUE_LIST_SUM_UNSUPPORTED(
            "%s cannot be the value of sumOfInt(...) or sumOfDouble(...). The value must be a lambda with one "
            + "parameter and an expression, such as l -> l.qty() * l.price(), or a reference to a component of "
            + "the record, such as Line::qty, because it is compiled to JavaScript and runs in the browser for "
            + "every item."),

    VALUE_LIST_ACTION_OUTSIDE_HANDLER(
            "'%s' changes the list, so it can only be called from an event handler. render() is compiled into "
            + "the page and runs again whenever a value changes, so an action there would repeat. Call it from "
            + "onClick(...) or another handler."),

    VALUE_LIST_ACTION_STATIC(
            "'%s' cannot be called in '%s'. A static component is rendered once on the server, so its list can "
            + "only be read. Make the component a ReactiveComponent to change the list."),

    VALUE_LIST_ACTION_SOURCE_UNSUPPORTED(
            "%s cannot be changed. An action is called on the list itself, such as tasks.add(task), because "
            + "where(...), sortedBy(...) and reversed() only describe how the list is shown."),

    VALUE_LIST_ACTION_NOT_STATE(
            "'%s' is not a @State field or a query of this component, so '%s' cannot change it. Only the component "
            + "that keeps a list in a @State field or in a query can change the list. Make the list a @State field of "
            + "this component, or change it in the component that keeps it. A row can change its own item with the "
            + "actions of its Ref: patch, replace and remove."),

    VALUE_LIST_WITHOUT_OWNER(
            "%s is a list without an owner, so it cannot be shown with each(...), given to a prop, or kept in a "
            + "local variable of the view. A row changes its item in the list that a @State field or a query keeps. "
            + "A list in a view must be a @State field, a prop, the data() of a query, one of these with where, "
            + "sortedBy or reversed, a field of a record in a @State field or in a query, or a field of the item of "
            + "a Ref. Keep the list in a @State field: ReactiveList.of(...) can be its first value."),

    VALUE_LIST_SORT_UNSUPPORTED(
            "%s cannot be the order of sortedBy(...). A list is sorted by one component of the record of an "
            + "item, written TaskData::data or t -> t.data(), because the order is read in the browser by the "
            + "name of the field."),

    VALUE_LIST_SORT_TYPE(
            "The list is sorted by '%s', and its type %s does not sort the same way on the server and in the "
            + "browser. Sort by a String, a primitive or its wrapper, a local date or time, or an Instant."),

    STMT_UNSUPPORTED("An event handler or a method of the component cannot contain %s. It may contain local variable declarations, "
            + "method calls, assignments, compound assignments, ++/--, if/else and return. An event handler may also contain try/catch/finally."),

    STMT_LOCAL_FIELD_NAME(
            "The local variable '%s' of a handler or a method has the name of a field. Give it a different name."),

    STMT_CATCH_PARAMETER_USE(
            "The parameter '%s' of a catch clause permits only getMessage() and details(). details() needs an "
            + "exception that implements ErrorDetails. Do not assign the parameter or give it to a method."),

    STMT_HELPER_RECURSION(
            "The method '%s' calls itself, also through other methods. The code of each called method becomes "
            + "a part of the page, so the calls cannot make a cycle."),

    STMT_HANDLER_SERVER_UNSUPPORTED(
            "The dependency '%s' is used where the server cannot run it. The server runs the largest expression "
            + "that uses a dependency and is not a browser operation, for example repository.save(draft) in "
            + "tasks.add(repository.save(draft)). Use the dependency in such an expression, or give it alone as an "
            + "argument to a method of the component."),

    STMT_RUN_WRITE_TARGET(
            "The statement writes '%s', but a statement that runs on the server writes only a @State field or a "
            + "local variable of the handler. The browser writes the value that the server gives."),

    STMT_RUN_EVENT(
            "A statement that runs on the server reads the event '%s'. The event stays in the browser. Read the "
            + "values that you need from the event in a statement before it, and use them."),

    STMT_RUN_CALLBACK(
            "A statement that runs on the server uses the callback '%s'. A callback is a function of the parent in "
            + "the browser, so the server cannot call it. Call it in the browser with the value that the server "
            + "gives, for example onCreate.accept(repository.create(title))."),

    STMT_RUN_FIELD(
            "A statement that runs on the server reads the field '%s', which has no @State. The browser keeps only "
            + "@State fields and props, so it has no value to send. Make it a @State field or a constant."),

    STMT_RUN_BROWSER_CHANGE(
            "'%s' changes a list or a row in a statement that runs on the server. The server changes only a copy, "
            + "and the browser does not see the change. Change the list in the browser with the value that the "
            + "server gives, for example tasks.add(repository.create(title))."),

    STMT_RUN_CLIENT_FUNCTION(
            "A statement that runs on the server uses the function '%s', which runs only in the browser. Call it in a "
            + "statement before this one, and give its result to the server, for example var text = Editor.text(); "
            + "and then repository.save(text)."),

    STMT_RUN_WIDGET(
            "A statement that runs on the server uses the widget of '%s', which exists only in the browser. Call its method "
            + "in a statement before this one, and give the result to the server, for example "
            + "var image = %1$s.get().imageUri(); and then repository.save(image)."),

    STMT_RUN_OUTER_ASSIGNMENT(
            "A statement that runs on the server assigns '%s' inside an expression. The server changes only a copy. "
            + "A statement that runs on the server writes a variable only as the whole statement, for example "
            + "total = repository.count(); or total += repository.count();."),

    STMT_RUN_THIS(
            "A statement that runs on the server uses '%s'. The server runs a copy of the statement in a static "
            + "method, which has no component. Use the fields by their names, and give other values to the server "
            + "as arguments."),

    STMT_RUN_INSTANCE_METHOD(
            "A statement that runs on the server calls the method '%s' of the component. The server runs a copy of "
            + "the statement in a static method, which has no component. Make the method static, or call it in the "
            + "browser with the value that the server gives."),

    STMT_RUN_HIDDEN_MEMBER(
            "A statement that runs on the server uses '%s', which is private, or protected in another package. The "
            + "server runs a copy of the statement in another class of the same package, which cannot see it. Make "
            + "it package-private or public."),

    STMT_RUN_TYPE_PARAMETER(
            "A statement that runs on the server uses the type parameter '%s'. The server runs a copy of the "
            + "statement in a static method, which has no type parameters. Use a type that is not a type parameter."),

    STMT_RUN_LOCAL_CLASS(
            "A statement that runs on the server uses the local or anonymous class '%s'. The server runs a copy of "
            + "the statement in another class, which cannot use it. Declare the class as a member of the component "
            + "or as a top-level class."),

    STMT_HANDLER_EVENT_OF_ANOTHER_ELEMENT(
            "'%s' takes the event of another element. A handler takes the event of the element that it is on, "
            + "for example Event<HTMLInputElement> on input, or no event."),
    
    STMT_HANDLER_REFERENCE_FOREIGN(
            "'%s' cannot be a handler. A handler can reference a method of this component, written as this::name, "
            + "a callback of this component that has the same parameters, or an action that needs no function: clear or add of a list, remove or update of a row. For another "
            + "action, write a lambda, for example () -> list.removeIf(it -> it.done())."),

    STMT_HANDLER_METHOD_INHERITED(
            "Method '%1$s' is declared in '%2$s', not in this component. A component is compiled from its own "
            + "class only, so a handler can call just the methods declared beside it. Move '%1$s' into the "
            + "component."),

    STMT_HANDLER_METHOD_NOT_VOID(
            "Method '%s' returns a value, so an event handler cannot call it. The call is compiled by inlining "
            + "the method's statements, and an inlined call leaves no value behind. Have the method assign its "
            + "result to a @State field and read that field instead."),

    STMT_HANDLER_METHOD_OVERLOADED(
            "Method '%1$s' is overloaded. A handler binds a method by name, as this::%1$s, and a name that "
            + "answers to several declarations cannot be bound. Give each overload its own name."),
    
    STMT_HANDLER_METHOD_IS_LOADER(
            "Method '%s' is a @Load method, so an event handler cannot call it. Loaders run on the server "
            + "before render(), and the browser has nothing to load with."),
    
    VIEW_CHILD_UNSUPPORTED(
            "An element cannot take a child of type '%s'. A child is written inline where the view is written: "
            + "an element, a component, Text.of(...), a ternary of those, or the rows of a ReactiveList. "
            + "Nothing here is executed, so a stream or a method of your own cannot give a child. To show a list, "
            + "keep the items in a ReactiveList. For records, give a key: "
            + "tasks.each(TaskData::id, task -> new Task(task)). For a String or a primitive, write no key: "
            + "names.each(name -> li(Text.of(name.get())))."),

    VIEW_STYLE_EMPTY(
            "'%s' gives no style. Give it one or more styles, for example 'style(ROW)' or 'style(ROW, DONE)'. "
            + "When there are more styles, the later style wins for the same property."),

    VIEW_ATTRIBUTE_UNSUPPORTED(
            "'%s' is not an attribute. Inside an attribute lambda only the builder's own attribute methods may be "
            + "called. Each one is declared with @AttributeDetails, so an attribute the framework does not have yet "
            + "can be added by declaring one more annotated method."),

    VIEW_ATTRIBUTES_NOT_A_CHAIN(
            "An element's attributes must be written as one chain of attribute calls, such as "
            + "it.cls(\"card\").onClick(this::save). Nothing here is executed, so the lambda holds no "
            + "statements and computes no values."),

    VIEW_SLOT_REPEATED(
            "Component '%s' shows the content '%s' more than once. Content that is passed from outside has "
            + "one place in the page, so show it one time."),

    VIEW_SLOT_UNUSED(
            "The content '%s' is a constructor parameter, but render() never shows it. Show it in the view, "
            + "or remove the parameter."),

    VIEW_SLOT_FORWARDED(
            "The content '%s' is passed straight to another component. Content can only be shown by the "
            + "component that receives it, so put it inside an element of this component."),

    VIEW_COMPONENT_BLUEPRINT_MISSING(
            "Component '%s' has no blueprint on the classpath, so the compiler cannot tell which constructor "
            + "argument is which prop. The module that declares it must be built with the obsession processor "
            + "and -Aobsession.emit=true, in the same version as this one."),

    VIEW_COMPONENT_BLUEPRINT_BROKEN(
            "The blueprint of component '%s' cannot be used: %s. Rebuild the module that declares it with the "
            + "same version of the obsession processor as this one."),

    VIEW_ELEMENT_FACTORY_UNSUPPORTED(
            "The element factory '%1$s' is declared in '%2$s'. A view can use only the elements of StaticElements "
            + "and ReactiveElements. The browser keeps the content of some elements, for example script and "
            + "textarea, as text. After a failure of the render, the server must close the markup of a component "
            + "inside such an element, and it cannot do this. Use an element of StaticElements or ReactiveElements."),

    VIEW_COMPONENT_UNSUPPORTED(
            "'%s' cannot be created here. A child component is written as 'new Name(arguments)' of a class that "
            + "implements ReactiveComponent or StaticComponent, with a constructor that is not varargs, and "
            + "without a class body."),

    NAME_UNRESOLVED(
            "'%s' cannot be found. Check the spelling and the imports. If another annotation processor generates "
            + "this name, it does not exist yet when the component is compiled."),

    NAME_ARGUMENTS_MISMATCH(
            "'%s' cannot be called with these arguments. Its declarations are %s. Give each parameter a value of "
            + "its type."),

    VIEW_COMPONENT_ARGUMENT_SERVER(
            "'%1$s' cannot be the argument '%2$s' of component '%3$s'. It has a parameter of the type '%5$s', and "
            + "'%4$s' gives no value for it. Only the server can give this value, so '%1$s' is a server handler. Change the type of "
            + "'%2$s' to a server handler, for example ServerHandler<%5$s>, or pass a handler without this parameter."),

    VIEW_COMPONENT_CONSTRUCTOR(
            "The arguments of '%s' do not agree with a constructor of component '%s'. Its constructors are: %s."),

    VIEW_BOUND_ARGUMENT_UNSUPPORTED(
            "%s is given to '%s', which is @Bound in '%s'. A @Bound field changes the field that it gets, so "
            + "pass a @State or @Bound field of this component, written as 'name' or 'this.name', or a component "
            + "of the item of a row, written as 'task.get().title()'."),

    VIEW_BOUND_TYPE_MISMATCH(
            "'%1$s' is of type '%2$s', and @Bound field '%3$s' is of type '%4$s'. Javac accepts it, but the "
            + "child could write a value that '%1$s' cannot keep. Make both fields the same type."),

    VIEW_SHAPE(
            "render() may contain local variable declarations and one return of a view at the end. It is "
            + "compiled to HTML and JavaScript rather than executed, so other statements cannot be part of it. "
            + "Found %s."),

    VIEW_LOCAL_NO_INITIALIZER(
            "The local variable '%s' has no value. Give it a value where you declare it."),

    VIEW_LOCAL_FIELD_NAME(
            "The local variable '%s' has the name of a field. Give it a different name."),

    VIEW_LOCAL_TYPE(
            "The local variable '%s' has the type %s. A local variable of render() can keep only a value: a "
            + "primitive, a String, an enum, a record, or a ReactiveList. Put a handler in a method and use "
            + "this::name."),

    VIEW_EACH_UNSUPPORTED(
            "This call of '%s' is not written in a form the compiler can read. A list is shown in place: "
            + "write list.each(TaskData::id, task -> new Task(task)), and put .empty(view) right after it."),

    VIEW_EACH_FACTORY_UNSUPPORTED(
            "The factory of a list must be a lambda with one parameter and an expression, such as "
            + "task -> new Task(task), or the constructor of a component that takes the Ref, written Task::new. "
            + "The parameter is the Ref of the row, and the expression is the view of one row."),

    VIEW_EACH_ROOT_UNSUPPORTED(
            "A row of a list must be one element or one component, and this one is %s. The page marks the row "
            + "by its root, so wrap the row in an element."),

    VIEW_EACH_KEY_UNSUPPORTED(
            "The key of a list must be a component of the record of an item, written TaskData::id or "
            + "t -> t.id(). The key is read in the browser by the name of the field, so a computed key "
            + "cannot be used. To use the item itself as the key, write each without a key: "
            + "names.each(name -> li(Text.of(name.get())))."),

    VIEW_EACH_KEY_TYPE(
            "A key of a list cannot have the type %s. A key must be a String or a primitive, "
            + "because the server and the browser write it as the same text. A list without a key "
            + "uses the item itself as the key, so a list of records must give a field of the record "
            + "as the key, written each(TaskData::id, task -> new Task(task))."),

    VIEW_CALLBACK_ARGUMENT_CONDITIONAL(
            "'%s' selects a callback for a component with a ternary. A callback of a component stays the same while "
            + "the component exists, so it cannot depend on a value. Pass one callback and put the condition into "
            + "it, for example () -> { if (editing) save(); else edit(); }. A ternary can select the handler of an "
            + "event, for example onClick(editing ? save : edit)."),

    VIEW_SLOT_IN_LIST(
            "Component '%s' shows the content '%s' inside a list. The content is shown once, and a row repeats, "
            + "so show it outside the list."),

    COMPONENT_NESTED(
            "Component '%1$s' is declared inside '%2$s'. A component must be a top-level class, because the "
            + "compiler makes a renderer and a blueprint only for a class that is directly in a package. Move '%1$s' out of '%2$s'. It can stay in the same file "
            + "if it is not public."),

    COMPONENT_EXTENDS_CLASS(
            "Component '%1$s' extends the class '%2$s'. A component is compiled from its own class only, so the "
            + "browser does not get the fields and the methods of '%2$s'. Remove 'extends', and declare the fields, "
            + "the loaders and the handlers in '%1$s'. To use the same view in two components, make it a component "
            + "and write it in the view of each."),

    COMPONENT_RECORD_STATE(
            "Component '%1$s' is a record, and its component '%2$s' has @State or @Bound. The fields of a record never "
            + "change, so a record can have only props. Remove the annotation, or make '%1$s' a class."),

    COMPONENT_RECORD_ACCESSOR(
            "Component '%1$s' is a record and declares its own method '%2$s()'. The browser gets the value that was "
            + "given for '%2$s' and does not call this method, so the server and the browser could show different "
            + "text. Remove the method, and calculate the value in render()."),

    COMPONENT_RENDER_MISSING(
            "Component '%1$s' does not declare a render() method with a body. A component is compiled from its own "
            + "class only, and render() gives its view. Declare render() in '%1$s'. An abstract class or an "
            + "interface without a view cannot be a component."),

    COMPONENT_FIELD_PRIVATE(
            "Field '%s' is private, and the renderer of the component must read it. The renderer is a generated "
            + "class in the package of the component, and it reads a @State field or a prop directly, without "
            + "reflection. Remove 'private' from the field."),

    COMPONENT_TYPE_PRIVATE(
            "Type '%1$s' is private, and a component cannot declare a private type. The renderer of the component is a "
            + "generated class in the same package, and Java does not let it use a private type. Remove 'private' from "
            + "'%1$s'."),

    COMPONENT_NAME_WITH_DOLLAR(
            "The name '%s' contains '$'. Names with '$' are reserved for the code that the framework generates. "
            + "Remove '$' from the name."),

    COMPONENT_STATE_INIT_READS_FIELD(
            "The initializer of the field '%s' reads the field '%s'. When the browser creates the component, "
            + "it computes the first values from the initializers alone, before any field has a value. Use a "
            + "literal or a constant, or take the value as a constructor parameter."),

    COMPONENT_STATE_HANDLER(
            "@State field '%s' contains a function. The server writes the state into the page as data, and a function "
            + "is not data. Keep a boolean or an enum in the state, and select the handler at the event, for example "
            + "onClick(editing ? save : edit)."),

    COMPONENT_LOADER_NOT_VOID(
            "Loader '%s' returns a value. The renderer calls a loader for the state that it writes, and does not "
            + "use a value. Make the method void and assign the data to a field."),

    COMPONENT_LOADER_STATIC(
            "Loader '%s' is static. The renderer calls a loader on the instance of the component that it renders. "
            + "Remove 'static'."),

    COMPONENT_LOADER_PRIVATE(
            "Loader '%s' is private. The renderer is a generated class in the package of the component, and it "
            + "calls the loader directly, without reflection. Remove 'private'."),

    COMPONENT_LOADER_OVERLOADED(
            "Loader '%s' is overloaded. The renderer calls a loader by its name, and the name must identify one "
            + "method. Give each method its own name."),

    COMPONENT_LOADER_PROP_ASSIGNED(
            "Loader '%1$s' assigns the prop '%2$s'. A prop belongs to the parent that gives it. Assign a @State "
            + "field, or a field that is not a prop."),

    COMPONENT_CONSTRUCTOR_BODY(
            "A constructor of a component may only assign a parameter to a field, as this.field = parameter, "
            + "and call this(...) with parameters. An initializer block is not permitted. When the "
            + "browser creates the component, it does not run Java code: it gets the props and the first state "
            + "from these assignments only. Compute the value in the parent and pass it, or give a @State field "
            + "a constant initializer."),

    COMPONENT_BOUND_DECLARATION(
            "@Bound field '%1$s' must be set once in each constructor, from a parameter, as 'this.%1$s = %1$s'. "
            + "It points to a field of the parent, so it cannot have its own value: no initializer, no static, "
            + "no final, no @State."),

    COMPONENT_BOUND_STATIC(
            "'%s' is a static component, so it has no event handlers and cannot change a @Bound field. Make it "
            + "a ReactiveComponent, or remove @Bound to only read the value."),

    COMPONENT_BOUND_LIST(
            "@Bound field '%s' is a ReactiveList. A list has its own operations, and a child cannot use them on "
            + "the list of its parent. Remove @Bound to only read the list, and give the child a callback prop "
            + "that changes the list in the parent."),

    STYLE_NOT_A_CHAIN(
            "A style must be a chain of declarations, like s -> s.color(...).display(...). "
            + "A block body cannot be compiled to CSS."),

    STYLE_DECLARATION_UNSUPPORTED(
            "'%s' is not a style declaration the compiler knows. Use a property method of the style "
            + "(color, display, ...)."),

    STYLE_CUSTOM_PROPERTY_INVALID(
            "'%s' cannot be the name of a custom property. The name must be a constant string like "
            + "\"--gap\", because it becomes part of a class name."),

    STYLE_VALUE_PATTERN_MISMATCH(
            "'%s' does not match the pattern %s required by this CSS function. Use a value of the expected form."),

    STYLE_UNSUPPORTED(
            "'%s' cannot be used as a style here. A style is a lambda like s -> s.color(...)."),

    STYLE_NESTED_SELECTOR(
            "'%s' cannot be written inside another pseudo-class or group style. A style like hover(...) or "
            + "groupHover(...) can only sit at the top level of a style, or inside when(...) and include(...)."),

    STYLE_GROUP_INVALID(
            "'%s' is not a group. Pass a static final Group field, like 'static final Group CARD = new Group();'. "
            + "The compiler names the group after that field."),
    
    STYLE_GROUP_CONDITIONAL(
            "group(...) marks the element itself, so '%s' cannot sit inside when(...), a pseudo-class style "
            + "or a group style."),

    STYLE_MATCH_CASES_INVALID(
            "'%s' cannot be used as match cases. Pass a lambda chain like "
            + "m -> m.on(Theme.DARK, dark -> dark.color(...)).otherwise(...): render() is compiled, not executed, "
            + "so the cases cannot be computed by a method call."),
    
    STYLE_MATCH_CONSTANT_INVALID(
            "'%s' cannot be matched. on(...) matches enum constants such as Theme.DARK, because every case is "
            + "written into the stylesheet at compile time."),
    
    STYLE_MATCH_DUPLICATE_CASE(
            "'%s' is matched twice in one match(...), so the later case could never apply."),
    
    STYLE_MATCH_OTHERWISE_MISPLACED(
            "'%s' follows otherwise(...). A match(...) takes at most one otherwise, and it must come after "
            + "every on(...)."),

    STYLE_FIELD_UNREACHABLE(
            "'%s' cannot be included: a style field must be final, and either static or a field of this component "
            + "referenced as 'name' or 'this.name'. The style is compiled once, so it cannot depend on another object."),
    
    STYLE_RECURSIVE(
            "Style '%s' includes itself, directly or through other styles. Remove the cycle."),

    LINK_ID_COLLISION(
            "Components '%s' and '%s' get the same id '%s'. An id is a hash of the class name, so rename "
            + "one of the classes."),

    LINK_UNIT_FORMAT(
            "Blueprint of '%s' cannot be read: %s. Rebuild the module that contains it."),

    LINK_UNIT_MISSING(
            "No blueprint was found for '%s'. If the class is in a library, build the library with "
            + "-Aobsession.emit=true so it writes its blueprints."),

    LINK_COMPONENT_CYCLE(
            "Component '%s' contains itself: %s. A component cannot include itself, directly or through other "
            + "components, also with @State or in a condition. Remove the recursion."),

    LINK_INLINE_PROP_MISSING(
            "Component '%s' is used without a value for its prop '%s'. The class changed after the module "
            + "that uses it was built. Rebuild that module."),

    LINK_SLOT_CONTENT_MISSING(
            "Component '%s' shows the content '%s' in its view, but the constructor that is called does not "
            + "set it. Call a constructor that does, or, if the class changed, rebuild the module that uses it."),

    LINK_PLAN_UNSUPPORTED(
            "Component '%s' uses %s in its view, and the render plan does not support it yet. "
            + "Remove it from the view until it is supported."),

    LINK_LOADER_IN_CREATED_UNIT(
            "Component '%s' has a loader, and it is a row of a list or in a branch of a condition, also through "
            + "other components. The browser creates such a component, and a loader runs only on the server. "
            + "Move the loader to the page, and give the data to the component as a prop. Or replace the loader "
            + "with a Query, which the browser can also run."),

    LINK_FIELD_WITHOUT_STATE(
            "Component '%s' reads the field '%s' in its view or in enabled of a query, and the field has no "
            + "@State. These may read only @State fields, props, and constants. Add @State to the field."),

    GEN_CSS_CLASS_CONFLICT(
            "Components '%s' and '%s' give the class '%s' two different rules: %s and %s. A class name is a "
            + "hash of its rule, and the compiler makes the names unique only among the components that it "
            + "compiles together. Change one of the two styles, or compile the two components together."),

    PAGE_PATH_INVALID(
            "Page '%s' has the path '%s', and this path is not valid. A path is '/', or '/' and segments with "
                    + "'/' between them. A segment has the characters A-Z, a-z, 0-9, '.', '_', '~', and '-', and is not "
                    + "'.' or '..'. A segment can also be a parameter, such as {id}: a name of the letters A-Z, a-z, "
                    + "the digits 0-9 and '_', in braces. The path does not end with '/'."),

    PAGE_PATH_DUPLICATE(
            "Pages '%s' and '%s' have the same path '%s'. Give one of the pages a different path."),

    PAGE_PATH_PARAM_DUPLICATE(
            "Page '%s' has the parameter '{%s}' more than once in its path. Each parameter of a path has its own "
            + "name. Give the other parameter a different name."),

    PAGE_PATH_PARAM_UNKNOWN(
            "Page '%s' has the parameter '{%s}' in its path, but its constructor has no parameter with this name. "
            + "The page shell gives each parameter of the path to the constructor parameter with the same name. "
            + "Add the parameter to the constructor, or remove it from the path."),

    PAGE_PARAM_TYPE(
            "Parameter '%s' of page '%s' has the type '%s'. A page gets its parameters from the URL as text, so a "
            + "parameter is a String, an int, a long, a boolean, an Integer, a Long, a Boolean, or an enum."),

    PAGE_PARAM_NOT_REQUIRED_PATH(
            "Parameter '%s' of page '%s' is in the path and has @NotRequired. Each URL of this page has all the "
            + "parameters of its path. Remove @NotRequired, or remove the parameter from the path to read it from "
            + "the query."),

    PAGE_PARAM_NOT_REQUIRED_PRIMITIVE(
            "Parameter '%s' of page '%s' has @NotRequired and the type '%s'. When the query does not have this "
            + "parameter, the page gets null, and a value of a primitive type cannot be null. Use the type '%s'."),

    PAGE_CONSTRUCTOR_MISSING(
            "Page '%s' has no constructor that its page shell can call. Add a constructor that is not private, "
            + "and do not make the class abstract."),

    PAGE_CONSTRUCTOR_AMBIGUOUS(
            "Page '%s' has %s constructors that are not private. The page shell makes the page with one "
            + "constructor, and gives it the parameters of the URL. Make the other constructors private."),

    PAGE_BOUND(
            "Page '%s' has the field '%s' with @Bound. A page has no parent, so no signal of a parent can be "
            + "bound to it. Use @State for a value that the page changes."),

    PAGE_HEAD_NOT_ON_PAGE(
            "'%s' has the method '%s' with @Head, but it has no @Page. Only a page has a head. Add @Page to the "
            + "component, or remove @Head."),

    PAGE_HEAD_DUPLICATE(
            "Page '%s' has more than one method with @Head: '%s' and '%s'. A page has one head. Put all the content "
            + "of the head into one method, and remove @Head from the other methods."),

    PAGE_HEAD_SIGNATURE(
            "Method '%s' has @Head, but it cannot be the head of the page. The head of the page is the HeadView "
            + "that the method returns. The page shell writes the expressions of this HeadView, and it has no "
            + "values for parameters. Make the method return HeadView, and remove its parameters."),

    PAGE_TITLE_DUPLICATE(
            "Page '%s' has %s titles. A page has at most one title: the title of @Page, or one title element in "
            + "the head method and its head components. The browser uses only the first. Remove the other titles."),

    HEAD_COMPONENT_STATE(
            "Head component '%s' has the @State field '%s'. A head component has no state: it gets all its values "
            + "through its constructor. Remove @State, and give the value through the constructor."),

    HEAD_COMPONENT_LOADER(
            "Head component '%s' has the loader '%s'. A head component has no loader. Load the data in the page, "
            + "and give it to the head component through its constructor."),

    HEAD_COMPONENT_HANDLER(
            "Head component '%s' has the handler '%s'. The head has no events, so a head component has no handler. "
            + "Remove the handler."),

    QUERY_FIELD_MODIFIERS(
            "Query '%s' must be final, and it must not be static or private. Each component has its own query, "
            + "which does not change, and the renderer is a generated class in the same package that reads it. "
            + "Write final Query<...>, without static and private."),

    QUERY_FIELD_STATE(
            "Query '%s' has @State. A query keeps its own value and status, and the view reads them with data() "
            + "and the status functions. Remove @State."),

    QUERY_CHAIN(
            "Query '%s' is not one chain that starts with Query.of(...) in the declaration of the field. The "
            + "compiler reads the query from its declaration only. Write it there, for example "
            + "Query.of((ProductService products) -> products.find(text)). After it, write debounce and enabled, "
            + "each at most one time."),

    QUERY_LAMBDA(
            "The argument of %2$s in the query '%1$s' must be a lambda whose body is one expression. The server runs "
            + "the lambda of of, and its parameters are the services that it uses, for example "
            + "Query.of((ProductService products) -> products.find(text)). The lambda of enabled has no parameters, "
            + "for example enabled(() -> text.length() > 2). Put longer code into a method of a service."),

    QUERY_DEBOUNCE(
            "Query '%s' has the debounce %s, which is not a constant pause. The compiler writes the pause into the "
            + "code for the browser. Write a whole number of at most six digits with ms or s, for example "
            + "debounce(\"300ms\")."),

    QUERY_STATIC_COMPONENT(
            "Component '%s' has the query '%s', but it is not a ReactiveComponent. A query runs again when state "
            + "changes, and this component has no state that changes. Make it a ReactiveComponent, or get the "
            + "data in a parent and give it to this component as a prop."),

    QUERY_AS_VALUE(
            "Query '%s' is used as a value. A query belongs to the component that declares it, so it cannot be a "
            + "prop, a parameter or a local variable. Give the result to the child: found.data()."),

    QUERY_ORDER(
            "Query '%1$s' reads the query '%2$s', which is not declared before it. The queries run in the order of their "
            + "declaration, so '%2$s' has no value yet. A query can read only the queries that are declared above it."),

    JS_MODULE_PATH(
            "'%s' is not the path of a JavaScript module. The path is <group>/<file>, for example "
            + "acme-charts/charts.js. The group has lower-case letters, digits and -. The file has letters, digits, "
            + "., - and _, and it ends with .js. The file is in META-INF/obsession/js/<group>/<file>."),

    JS_FUNCTION_WITHOUT_MODULE(
            "Method '%s' has @JsFunction, but its class %s has no @JsModule. The browser imports the function from the "
            + "module of its class. Write @JsModule(\"<group>/<file>\") on this class."),

    JS_FUNCTION_NOT_STATIC(
            "Method '%s' has @JsFunction, but it is not static. A function of a JavaScript module has no object. "
            + "Make the method static."),

    JS_FUNCTION_SIDE(
            "The declaration of the method '%s' does not agree with its @JsFunction. A function that only the browser "
            + "runs is a native method, and its annotation has no server. A function that the server also runs has a "
            + "Java body and @JsFunction(server = Side.JAVA)."),

    JS_FUNCTION_NOT_PUBLIC(
            "Method '%s' has @JsFunction(server = Side.JAVA), but the method or its class %s is not public. The page can "
            + "be in a different package, and its generated Java code calls this method. Make both public."),

    JS_FUNCTION_NAME(
            "Method '%s' has the JavaScript name '%s', which a module cannot export. Write the name of the exported "
            + "function: letters, digits, _ and $, without a digit at the start."),

    JS_FUNCTION_PARAMETER(
            "Parameter '%s' of the function '%s' has the type '%s', which cannot go to JavaScript. A parameter is a "
            + "String, a primitive or its wrapper, an enum, a local date or time, an Instant, or a record or a list of "
            + "these types. A native method can also have an element, such as HTMLElement, and a functional interface "
            + "whose parameters and result have these types, but not a handler of the server, such as ServerHandler."),

    JS_FUNCTION_RESULT(
            "Function '%s' has the result type '%s', which cannot come from JavaScript. A result is void, a String, a "
            + "primitive or its wrapper, an enum, a local date or time, an Instant, or a record or a list of these "
            + "types. A native method can also give Widget or an interface that extends it."),

    JS_FUNCTION_INVALID(
            "Function '%s' comes from a library, and its declaration is not correct: its class has no @JsModule with "
            + "a path such as acme-charts/charts.js, or the function is not static, or its last parameter has the form "
            + "Type... . Compile the library with the obsession annotation processor to see the error."),

    JS_FUNCTION_OUTSIDE_HANDLER(
            "'%s' runs only in the browser, so it can only be called from an event handler. The server also computes "
            + "the values of render() and the first values of the fields, and it cannot run this function. Call it "
            + "from onClick(...) or another handler, and keep its result in a @State field. If the server can compute the "
            + "same value, give the method a Java body and @JsFunction(server = Side.JAVA)."),

    JS_FUNCTION_CALLBACK_DEPENDENCY(
            "The argument '%s' of the function '%s' uses a dependency of the handler. JavaScript calls this argument in "
            + "the browser, also after the handler ends, so the server cannot run its code. Get the value before the "
            + "call, for example var limit = repository.limit(); and use limit in the lambda."),

    JS_WIDGET_PARAMETER(
            "Function '%s' gives a widget, but its first parameter is not an element. The browser makes a widget in an "
            + "element of the page. Make the first parameter an element, for example HTMLElement el."),

    JS_WIDGET_CALL(
            "'%s' is not the call of a widget function. mount has one lambda, and its body is one call of a native "
            + "method with @JsFunction that gives a Widget. The first argument is the parameter of the lambda, for "
            + "example mount(el -> Charts.line(el, points))."),

    JS_WIDGET_ELEMENT(
            "The argument '%s' uses the element '%s'. Only the first argument of a widget function is the element, and "
            + "the module of the function has it. Give the other arguments values, or a lambda that does not use the "
            + "element."),

    JS_WIDGET_OUTSIDE_MOUNT(
            "'%s' makes a widget, so it can only be called in the lambda of mount, for example "
            + "div(it -> it.mount(el -> Charts.line(el, points))). The framework then updates the widget and destroys it."),

    JS_WIDGET_REPEATED(
            "The element has more than one mount. The widget owns the content of its element, so an element has one "
            + "widget. Put each widget in an element of its own."),

    JS_WIDGET_CHILD(
            "The element has mount, so its content belongs to the widget, and the browser cannot change this child: %s. "
            + "Only constant children are possible here, for example the text \"Loading\". Put the child next to the "
            + "element."),

    JS_WIDGET_METHOD_PARAMETER(
            "Parameter '%s' of the method '%s' of the widget '%s' has the type '%s', which cannot go to JavaScript. A "
            + "parameter is a String, a primitive or its wrapper, an enum, a local date or time, an Instant, a record or "
            + "a list of these types, or a functional interface whose parameters and result have these types, but not a "
            + "handler of the server, such as ServerHandler."),

    JS_WIDGET_METHOD_RESULT(
            "Method '%s' of the widget '%s' has the result type '%s', which cannot come from JavaScript. A result is "
            + "void, a String, a primitive or its wrapper, an enum, a local date or time, an Instant, or a record or a "
            + "list of these types."),

    JS_WIDGET_METHOD_RESERVED(
            "The name '%s' is not possible for a method of the widget '%s'. The framework calls update and destroy of "
            + "each widget. Give the method a different name in Java and in the JavaScript module."),

    JS_WIDGET_METHOD_DEFAULT(
            "Method '%s' of the widget '%s' is a default method. The widget is a JavaScript object, so it does not have "
            + "the Java body. Remove the body and write the function in the JavaScript module, or make the method static."),

    JS_WIDGET_METHOD_OVERLOADED(
            "Widget '%s' has more than one method '%s'. The widget is a JavaScript object, which has one function for "
            + "each name. Give each method a name of its own."),

    JS_WIDGET_METHOD_INVALID(
            "Method '%s' comes from a library, and its declaration is not correct: it has the name update or destroy, or "
            + "it is a default method, or its last parameter has the form Type... . Compile the library with the "
            + "obsession annotation processor to see the error."),

    JS_WIDGET_REF_FIELD(
            "WidgetRef '%s' is not declared correctly. A component owns its references, so a reference cannot be a prop "
            + "or state. Write final WidgetRef<...> %1$s = new WidgetRef<>(); without static, @State and @Bound."),

    JS_WIDGET_REF_NOT_MOUNTED(
            "No mount uses the WidgetRef '%s', so %1$s.get() is always null. Give the field to the mount of the widget in "
            + "render(), for example mount(%1$s, el -> Charts.line(el, points)), or remove the field."),

    JS_WIDGET_REF_REPEATED(
            "More than one mount uses the WidgetRef '%s'. A field holds one widget. Declare a WidgetRef for each mount, also "
            + "if the elements are in different branches of a condition."),

    JS_WIDGET_REF_IN_LIST(
            "The mount of the WidgetRef '%s' is in a row of a list. Each row makes a widget, and one field cannot hold all "
            + "of them. Make the row a component, and declare the WidgetRef in it."),

    JS_WIDGET_REF_AS_VALUE(
            "'%s' is not possible here. A WidgetRef belongs to the component that declares it: only mount and get() use "
            + "the field, and it cannot be a prop, a parameter or a local variable. To let a child use the widget, give "
            + "the child a handler, for example () -> chart.get().reset()."),

    JS_WIDGET_REF_READ(
            "'%s' gives a widget, and a widget is not a value. Call its method directly, for example "
            + "chart.get().imageUri(), or compare it with null."),

    JS_WIDGET_REF_OUTSIDE_HANDLER(
            "'%s' is possible only in the code of an event handler. The server also runs render(), the first values of the "
            + "fields and the loaders, and the widget exists only in the browser. Call it from onClick(...) or another "
            + "handler, and keep the result in a @State field.");


    ErrorCode(String template) {
        this.template = template;
    }

    private final String template;

    public String id() {
        return "OBS-" + name().replace('_', '-');
    }

    public String format(Object... args) {
        return id() + ": " + template.formatted(args);
    }
}
