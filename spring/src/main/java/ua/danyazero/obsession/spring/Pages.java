package ua.danyazero.obsession.spring;

import ua.danyazero.obsession.runtime.PageEntry;
import ua.danyazero.obsession.runtime.PageIndex;
import ua.danyazero.obsession.runtime.PageShell;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class Pages {

    private final List<Page> all;

    private Pages(List<Page> all) {
        this.all = List.copyOf(all);
    }

    public List<Page> all() {
        return all;
    }

    static Pages load(ClassLoader loader) throws IOException {
        var pages = new ArrayList<Page>();
        for (var url : Collections.list(loader.getResources(PageIndex.FILE))) {
            var index = url.toString();

            for (var entry : entries(index, indexContent(url))) {
                pages.add(new Page(index, entry, shell(loader, entry, index)));
            }
        }

        return new Pages(pages);
    }

    private static String indexContent(URL url) throws IOException {
        try (var in = url.openStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static List<PageEntry> entries(String index, String content) {
        try {
            return PageIndex.read(index, content);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(e.getMessage() + ". Build the module of this index again.", e);
        }
    }

    private static PageShell shell(ClassLoader loader, PageEntry entry, String index) {
        try {
            var type = Class.forName(entry.shell(), true, loader);

            return (PageShell) type.getConstructor().newInstance();
        } catch (ExceptionInInitializerError e) {
            throw new IllegalStateException("The page " + entry.page() + " (from " + index + ") cannot start, because the initializer of a static field failed: "
                                            + e.getCause(), e);
        } catch (ReflectiveOperationException | ClassCastException | LinkageError e) {
            throw new IllegalStateException("The page shell " + entry.shell() + " of the page " + entry.page()
                                            + " (from " + index + ") cannot be created. Build the module of this page again.", e);
        }
    }
}
