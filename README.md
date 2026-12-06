# Obsession

Obsession lets you write a web UI in plain Java. A page is an ordinary class with fields and a
`render()` method. When you build the project, Obsession compiles the page into HTML and a small
JavaScript module. The server sends the HTML, and the browser makes it live. You write no
templates, no controllers and no JavaScript.

```java
@Page(path = "/", title = "Counter")
public class Counter implements ReactiveComponent {

    @State int value;

    @Override
    public ReactiveView render() {
        return div(
                button(it -> it.onClick(() -> value--), Text.of("-")),
                span(Text.of(value)),
                button(it -> it.onClick(() -> value++), Text.of("+"))
        );
    }
}
```

## Features

- **Component-Based Architecture:** build a page out of small Java classes and compose them, the
  way you compose any other object.
- **Reactive State Management:** mark a field `@State`, change it in an event handler, and the
  browser shows the new value.
- **Reactive Lists:** keep a list in a `@State` field, filter and sort it, and change an item from
  its own row. Only the rows that changed are updated in the browser.
- **Scoped Styling:** write CSS as typed Java calls, right on the element that needs it. No class
  names to invent, no separate stylesheet to keep in sync.
- **Server Rendering:** the first response is complete HTML. The browser takes over that HTML; it
  does not build the page again.
- **Compile-Time Checks:** a mistake in `render()` or in a handler is a compiler error with a
  message that tells you what to write instead, not a blank page in the browser.
- **Routing:** `@Page` makes a class its own endpoint.
- **Spring Boot Integration:** add the modules and everything is wired for you: beans, generated
  assets and a mapping for every page.

## Demo projects

- [obsession-starter](https://github.com/danyazero/obsession-starter): the smallest Obsession
  application, a counter on one page. It shows `@State`, styles that change with the state, a
  component that takes other elements as its content, and a `<head>` with a web font. Clone it
  to start a new project.
- [obsession-todo](https://github.com/danyazero/obsession-todo): a todo list. It shows a
  `ReactiveList` in a `@State` field, a row component that changes and removes its own task, a
  child component that sends a new task to its parent, an empty view, and styles that change on
  hover of a parent.

## Build a todo app

This section builds a small todo app step by step. Each step adds one idea. At the end you have
the full app in four short classes.

### 1. Add Obsession to a Spring Boot application

Obsession needs **Java 21** and a **Spring Boot 4.2** application with Spring MVC. Releases are
published through [JitPack](https://jitpack.io/#danyazero/obsession). Add the repository and two
dependencies to `build.gradle`:

```groovy
repositories {
    mavenCentral()
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.danyazero.obsession:obsession-spring-boot-starter:v0.2.0'
    annotationProcessor 'com.github.danyazero.obsession:processor:v0.2.0'
}
```

- `obsession-spring-boot-starter` serves the pages. It brings the Obsession API, the browser
  runtime and Spring MVC.
- `processor` compiles the pages when you build the project. Without it, the application starts,
  but it has no pages.

### 2. Show a page

A page is a class with `@Page`. It implements `ReactiveComponent`, and its `render()` method
returns the view. Elements such as `main`, `h1` and `div` are static methods of
`ReactiveElements`:

```java
import ua.danyazero.obsession.api.Page;
import ua.danyazero.obsession.api.Text;
import ua.danyazero.obsession.api.component.ReactiveComponent;
import ua.danyazero.obsession.api.view.ReactiveView;

import static ua.danyazero.obsession.api.elements.ReactiveElements.*;

@Page(path = "/", title = "Todo")
public class TodoPage implements ReactiveComponent {

    @Override
    public ReactiveView render() {
        return main(
                h1(Text.of("Todo"))
        );
    }
}
```

Run the application with `./gradlew bootRun` and open http://localhost:8080. Spring has a mapping
for `/` now. You did not write it: the processor found the page when it compiled the project.

### 3. Show the tasks

A task is a record:

```java
public record Task(int id, String title, boolean done) { }
```

The page keeps its tasks in a `ReactiveList` in a `@State` field. `each(...)` shows one row for
each task:

```java
@State ReactiveList<Task> tasks = ReactiveList.of(
        new Task(1, "Read the README", true),
        new Task(2, "Build a todo app", false)
);

@Override
public ReactiveView render() {
    return main(
            h1(Text.of("Todo")),
            ul(tasks.each(Task::id, TaskRow::new))
    );
}
```

The first argument of `each(...)` is the key of an item. With the key, the browser knows which row
belongs to which task, so it updates only the rows that changed. The second argument makes the
row. A row is a component of its own:

```java
public class TaskRow implements ReactiveComponent {

    Ref<Task> task;

    public TaskRow(Ref<Task> task) {
        this.task = task;
    }

    @Override
    public ReactiveView render() {
        return li(Text.of(task.get().title()));
    }
}
```

A row does not get a copy of the task. It gets a `Ref<Task>`, a reference to its place in the
list. `task.get()` reads the task.

### 4. Change a task from its row

A `Ref` can also change its task. `set(...)` gives a new value to one component of the record, and
`remove()` takes the task out of the list:

```java
@Override
public ReactiveView render() {
    return li(
            input(it -> it
                    .type("checkbox")
                    .checked(task.get().done())
                    .onClick(() -> task.set(Task::done, !task.get().done()))),
            span(Text.of(task.get().title())),
            button(it -> it.onClick(() -> task.remove()), Text.of("Delete"))
    );
}
```

The lambda in `onClick(...)` is an event handler. It runs in the browser: the processor compiled
it to JavaScript. The list belongs to the page, but the row can change its own task through its
`Ref`.

### 5. Add a task

The form for a new task is one more component. It keeps the text of the input in its own `@State`
field:

```java
public class NewTask implements ReactiveComponent {

    Consumer<String> onAdd;

    @State String title = "";

    public NewTask(Consumer<String> onAdd) {
        this.onAdd = onAdd;
    }

    void add() {
        onAdd.accept(title);
        title = "";
    }

    @Override
    public ReactiveView render() {
        return div(
                input(it -> it
                        .placeholder("What needs to be done?")
                        .value(title)
                        .onKeyUp(e -> title = e.target.value)),
                button(it -> it.onClick(this::add), Text.of("Add"))
        );
    }
}
```

A handler can take the event: `e.target` is the input. A handler can also be a method of the
component, such as `this::add`.

`NewTask` does not know about the list. It only calls `onAdd`, and the page decides what to do
with the title. Only the component that keeps a list in a `@State` field can add to it:

```java
@State int nextId = 3;

@Override
public ReactiveView render() {
    return main(
            h1(Text.of("Todo")),
            new NewTask(title -> tasks.add(new Task(nextId++, title, false))),
            ul(tasks.each(Task::id, TaskRow::new))
    );
}
```

You use a component as you use any Java object: you call its constructor.

### 6. Count and filter the tasks

The page can read the list in `render()`. `count(...)` gives the number of open tasks, and
`where(...)` shows only some of them. `empty(...)` gives the view for an empty list:

```java
@State boolean hideDone;

@Override
public ReactiveView render() {
    return main(
            h1(Text.of("Todo")),
            new NewTask(title -> tasks.add(new Task(nextId++, title, false))),
            ul(
                    tasks.where(t -> !hideDone || !t.done())
                            .each(Task::id, TaskRow::new)
                            .empty(p(Text.of("Nothing to do.")))
            ),
            footer(
                    span(Text.of(tasks.count(t -> !t.done()) + " left")),
                    button(it -> it.onClick(() -> hideDone = !hideDone),
                            Text.of(hideDone ? "Show done" : "Hide done"))
            )
    );
}
```

When you click a checkbox, the counter changes. When you click "Hide done", the done tasks go
away. You did not tell the page what to update: it knows which values each part of the view reads.

`where(...)` only changes what you see. The list still has all the tasks, and each row still
changes its own task. To change the order, use `sortedBy(Task::title)` or `reversed()` in the
same way.

### 7. Style it

A style is a field of type `Style`. You give it to an element with `style(...)`:

```java
final Style ROW = s -> s
        .display(Display.FLEX)
        .alignItems(AlignItems.CENTER)
        .gap(px(8));

final Style TITLE = s -> s
        .flexGrow(1)
        .when(task.get().done(), st -> st
                .textDecoration(TextDecoration.LINE_THROUGH)
                .opacity(0.5));
```

```java
return li(it -> it.style(ROW),
        input(...),
        span(it -> it.style(TITLE), Text.of(task.get().title())),
        button(...)
);
```

`px(...)` comes from `Css`, and `Display`, `AlignItems` and the other values are enums, so you
cannot misspell a property or a value. A style can read the state: `when(...)` adds the
declarations only while the task is done. The styles of one component do not leak into other
components.

### The full app

```java
@Page(path = "/", title = "Todo")
public class TodoPage implements ReactiveComponent {

    @State ReactiveList<Task> tasks = ReactiveList.of(
            new Task(1, "Read the README", true),
            new Task(2, "Build a todo app", false)
    );
    @State int nextId = 3;
    @State boolean hideDone;

    @Override
    public ReactiveView render() {
        return main(it -> it.style(PAGE),
                h1(Text.of("Todo")),
                new NewTask(title -> tasks.add(new Task(nextId++, title, false))),
                ul(it -> it.style(LIST),
                        tasks.where(t -> !hideDone || !t.done())
                                .each(Task::id, TaskRow::new)
                                .empty(p(Text.of("Nothing to do.")))
                ),
                footer(it -> it.style(FOOTER),
                        span(Text.of(tasks.count(t -> !t.done()) + " left")),
                        button(it -> it.onClick(() -> hideDone = !hideDone),
                                Text.of(hideDone ? "Show done" : "Hide done"))
                )
        );
    }

    final Style PAGE = s -> s
            .maxWidth(px(480))
            .margin(px(40), Auto.AUTO)
            .fontFamily(GenericFamily.SANS_SERIF);

    final Style LIST = s -> s
            .padding(px(0));

    final Style FOOTER = s -> s
            .display(Display.FLEX)
            .justifyContent(JustifyContent.SPACE_BETWEEN);
}
```

```java
public class TaskRow implements ReactiveComponent {

    Ref<Task> task;

    public TaskRow(Ref<Task> task) {
        this.task = task;
    }

    @Override
    public ReactiveView render() {
        return li(it -> it.style(ROW),
                input(it -> it
                        .type("checkbox")
                        .checked(task.get().done())
                        .onClick(() -> task.set(Task::done, !task.get().done()))),
                span(it -> it.style(TITLE), Text.of(task.get().title())),
                button(it -> it.onClick(() -> task.remove()), Text.of("Delete"))
        );
    }

    final Style ROW = s -> s
            .display(Display.FLEX)
            .alignItems(AlignItems.CENTER)
            .gap(px(8));

    final Style TITLE = s -> s
            .flexGrow(1)
            .when(task.get().done(), st -> st
                    .textDecoration(TextDecoration.LINE_THROUGH)
                    .opacity(0.5));
}
```

`NewTask` and `Task` are the same as in steps 5 and 3. For a larger version of this app, see
[obsession-todo](https://github.com/danyazero/obsession-todo).

## How it works

`render()` does not run on every change. The processor reads it when you compile the project, so
it must be code that the processor can understand: elements, components, `@State` fields,
constructor parameters, lists and simple expressions. From it, the processor makes:

- Java code that writes the HTML of the page on the server,
- a JavaScript module that connects that HTML to the state and runs the event handlers,
- a stylesheet with the styles of every component.

If `render()` or a handler uses something that cannot run in the browser, the build fails with an
`OBS-...` error at that line.
