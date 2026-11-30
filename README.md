## Reactive web UI in plain Java: server-rendered, hydrated in the browser.

A component is an ordinary Java class with a render() method. You write it with fields, constructors, lambdas and records: nothing but the Java you already know.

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

### Features

- Component-Based Architecture: build a page out of small Java classes and compose them, the way you compose any other object.
- Reactive State Management: mark a field @State, change it in an event handler, and the browser shows the new value.
- Scoped Styling: write CSS as typed Java calls, right on the element that needs it. No class names to invent, no separate stylesheet to keep in sync.
- Routing: a page can be its own endpoint. The values from the URL arrive as constructor parameters, with the types you declared.
- Spring Boot Integration: add the modules and everything is wired for you: beans, generated assets, the action endpoint and a mapping for every page.

## Get started

Obsession needs **Java 21** and a **Spring Boot 4.2** application with Spring MVC.

### Start a new project

[obsession-starter](https://github.com/danyazero/obsession-starter) is a Spring Boot application
with everything already wired. Clone and run it:

```bash
git clone https://github.com/danyazero/obsession-starter.git
cd obsession-starter
./gradlew bootRun
```

Open http://localhost:8080 and you see a counter. Its source is in `src/main/java`: change it,
run `./gradlew bootRun` again, and reload the page.

### Add Obsession to an existing application

Releases are published through [JitPack](https://jitpack.io/#danyazero/obsession). Add the
repository and two dependencies to `build.gradle`:

```groovy
repositories {
    mavenCentral()
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.danyazero.obsession:obsession-spring-boot-starter:v0.1.0'
    annotationProcessor 'com.github.danyazero.obsession:processor:v0.1.0'
}
```

- `obsession-spring-boot-starter` serves the pages. It brings the Obsession API, the browser
  runtime and Spring MVC.
- `processor` compiles the pages when you build the project. Without it, the application starts,
  but it has no pages.

### Write your first page

Add a class with `@Page` anywhere in your sources:

```java
@Page(path = "/hello", title = "Hello")
public class Hello implements ReactiveComponent {

    @State int clicks = 0;

    @Override
    public ReactiveView render() {
        return button(it -> it.onClick(() -> clicks++), Text.of("Clicked " + clicks + " times"));
    }
}
```

Run the application and open http://localhost:8080/hello. The server renders the page, and the
browser makes the button live. You write no controller, no template and no JavaScript.
