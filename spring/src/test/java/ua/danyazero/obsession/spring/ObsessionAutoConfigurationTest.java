package ua.danyazero.obsession.spring;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import ua.danyazero.obsession.runtime.ActionDispatcher;
import ua.danyazero.obsession.runtime.PageEntry;
import ua.danyazero.obsession.runtime.PageIndex;
import ua.danyazero.obsession.runtime.PageRender;
import ua.danyazero.obsession.runtime.PageRequest;
import ua.danyazero.obsession.runtime.PageShell;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ObsessionAutoConfigurationTest {

    private final WebApplicationContextRunner web = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ObsessionAutoConfiguration.class));

    @Test
    void autoConfiguration_isRegistered() {
        var names = ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()).getCandidates();

        assertTrue(names.contains(ObsessionAutoConfiguration.class.getName()), names.toString());
    }

    @Test
    void pagesOfTheClasspath_areLoaded() {
        web.run(context -> {
            var pages = context.getBean(Pages.class).all();

            assertEquals(List.of("/broken", "/counter", "/draft", "/items/{id}", "/tasks", "/unavailable"), pages.stream().map(it -> it.entry().path()).toList());
            assertEquals("ua.danyazero.obsession.spring.pages.Counter$$Page", pages.get(1).shell().getClass().getName());
        });
    }

    @Test
    void applicationWithoutServlets_hasNoPages() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ObsessionAutoConfiguration.class))
                .run(context -> assertTrue(context.getBeansOfType(Pages.class).isEmpty()));
    }

    @Test
    void invalidIndex_stopsTheApplication(@TempDir Path root) throws IOException {
        web.withClassLoader(index(root, "- path: /\n")).run(context -> {
            var failure = failure(context.getStartupFailure(), "The page index");

            assertEquals("The page index '" + root.resolve(PageIndex.FILE).toUri().toURL() + "' has an invalid item: "
                         + "the item has no field 'page'. Build the module of this index again.", failure.getMessage());
        });
    }

    @Test
    void shellThatIsNotOnTheClasspath_stopsTheApplication(@TempDir Path root) throws IOException {
        var index = PageIndex.write(List.of(
                new PageEntry("/missing", "app.Missing", "app.Missing$$Page", "a.js", "r.js", List.of(), null)));

        web.withClassLoader(index(root, index)).run(context -> {
            var failure = failure(context.getStartupFailure(), "The page shell");

            assertEquals("The page shell app.Missing$$Page of the page app.Missing (from "
                         + root.resolve(PageIndex.FILE).toUri().toURL() + ") cannot be created. "
                         + "Build the module of this page again.", failure.getMessage());
            assertInstanceOf(ClassNotFoundException.class, failure.getCause());
        });
    }

    @Test
    void sharedConstantWhoseInitializerFails_stopsTheApplication(@TempDir Path root) throws IOException {
        var index = PageIndex.write(List.of(
                new PageEntry("/charts", "app.Charts", ShellWithAConstant.class.getName(), "a.js", "r.js", List.of(), null)));

        web.withClassLoader(index(root, index)).run(context -> {
            var failure = failure(context.getStartupFailure(), "The page app.Charts");

            assertEquals("The page app.Charts (from " + root.resolve(PageIndex.FILE).toUri().toURL() + ") cannot start, "
                         + "because the initializer of a static field failed: java.lang.IllegalArgumentException: The height is -1", failure.getMessage());
        });
    }

    @Test
    void fileThatIsNotOnTheClasspath_stopsTheApplication(@TempDir Path root) throws IOException {
        web.withClassLoader(index(root, other("missing.js"))).run(context -> {
            var failure = failure(context.getStartupFailure(), "The file");

            assertEquals("The file 'missing.js' of the page 'app.Other' is not in META-INF/obsession/. "
                         + "Build the module of the page again.", failure.getMessage());
        });
    }

    @Test
    void moduleThatIsNotOnTheClasspath_stopsTheApplication(@TempDir Path root) throws IOException {
        var index = PageIndex.write(List.of(new PageEntry("/charts", "app.Charts", "ua.danyazero.obsession.spring.pages.Counter$$Page",
                "a.js", "r.js", List.of("acme-forms/validators.js", "acme-charts/charts.js"), null)));

        web.withClassLoader(index(root, index)).run(context -> {
            var failure = failure(context.getStartupFailure(), "The JavaScript module");

            assertEquals("The JavaScript module 'acme-charts/charts.js' of the page 'app.Charts' is not in META-INF/obsession/js/. "
                         + "Add the file to the resources of the application, or add the library that has it.", failure.getMessage());
        });
    }

    @Test
    void fileWithAnUnknownType_stopsTheApplication(@TempDir Path root) throws IOException {
        web.withClassLoader(index(root, other("other.txt"))).run(context -> {
            var failure = failure(context.getStartupFailure(), "The file");

            assertEquals("The file 'other.txt' of the page 'app.Other' has an unknown type. "
                         + "A page file ends with .js or .css.", failure.getMessage());
        });
    }

    @Test
    void actionsOfTheClasspath_areLoaded() {
        web.run(context -> assertNotNull(context.getBean(ActionDispatcher.class)));
    }

    @Test
    void actionPathWithASlashAtTheEnd_stopsTheApplication() {
        web.withPropertyValues("obsession.actions.path=/calls/").run(context -> {
            var failure = failure(context.getStartupFailure(), "The path of the action endpoint");

            assertEquals("The path of the action endpoint (obsession.actions.path) has one or more segments, "
                         + "each with a '/' before it, and no '/' at the end, but is '/calls/'", failure.getMessage());
        });
    }

    static final class Options {
        static final Object SALES = height(-1);

        private static Object height(int height) {
            throw new IllegalArgumentException("The height is " + height);
        }
    }

    public static final class ShellWithAConstant implements PageShell {
        private static final Object C0 = Options.SALES;

        @Override
        public PageRender create(PageRequest request) {
            throw new AssertionError("The page does not start");
        }
    }

    private static String other(String bundle) {
        return PageIndex.write(List.of(new PageEntry(
                "/other", "app.Other", "ua.danyazero.obsession.spring.pages.Counter$$Page", bundle, "r.js", List.of(), null)));
    }

    private ClassLoader index(Path root, String text) throws IOException {
        var file = root.resolve(PageIndex.FILE);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);

        return new URLClassLoader(new URL[] { root.toUri().toURL() }, getClass().getClassLoader());
    }

    private static Throwable failure(Throwable failure, String start) {
        while (!failure.getMessage().startsWith(start)) failure = failure.getCause();
        return failure;
    }
}
