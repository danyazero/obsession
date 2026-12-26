<h1 align="center">Obsession</h1>

<p align="center">
  <a href="https://obsession-framework.github.io/?utm_campaign=v0.3.4&utm_source=github">About</a>
  &nbsp;•&nbsp;
  <a href="https://obsession-framework.github.io/start/introduction/?utm_campaign=v0.3.4&utm_source=github">Documentation</a>
</p>

Obsession lets you write a web UI in plain Java. A page is an ordinary class with reactive fields
and a method that returns its view. When you build the project, Obsession compiles the page into
HTML and a small JavaScript module. The server sends the HTML, and the browser makes it live. You
write no templates, no controllers and no JavaScript.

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

A click changes `value` in the browser, and only the `span` that reads it updates. An event handler
can also call your Spring services: only the part that uses a bean runs on the server. A mistake in
`render()` or in a handler stops the build with a message that tells you what to change. Read more
in the [Introduction](https://obsession-framework.github.io/start/introduction/?utm_campaign=v0.3.4&utm_source=github).

## Get started

Obsession needs **Java 21** and a **Spring Boot 4.2** application with Spring MVC. Releases are
published through [JitPack](https://jitpack.io/#danyazero/obsession). Add the repository and two
dependencies to `build.gradle`:

```groovy
repositories {
    mavenCentral()
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.danyazero.obsession:obsession-spring-boot-starter:v0.3.4'
    annotationProcessor 'com.github.danyazero.obsession:processor:v0.3.4'
}
```

For Maven, and for the steps that follow, see
[Installation](https://obsession-framework.github.io/start/installation/?utm_campaign=v0.3.4&utm_source=github). To learn the main
features in ten short steps, [build a todo app](https://obsession-framework.github.io/guides/todo/?utm_campaign=v0.3.4&utm_source=github).

## Examples

- [obsession-starter](https://github.com/danyazero/obsession-starter): the smallest application, a
  counter on one page. Clone it to start a new project.
- [obsession-todo](https://github.com/danyazero/obsession-todo): a todo list with a reactive list, row
  components and a child that sends a new task to its parent.

## License

Copyright 2026 Daniil Mozzhukhin

Licensed under the Apache License, Version 2.0. See [LICENSE](LICENSE).
