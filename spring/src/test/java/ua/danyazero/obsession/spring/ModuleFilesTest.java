package ua.danyazero.obsession.spring;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class ModuleFilesTest {

    @TempDir
    Path root;

    @Test
    void filesOfAllJars_andOfTheApplication_areFound() throws IOException {
        var modules = load(
                jar("charts.jar", "acme-charts/charts.js", "draw", "acme-charts/lib/zod.min.js", "zod"),
                jar("forms.jar", "acme-forms/validators.js", "valid"),
                directory("app", "app/my widget.js", "widget"));

        assertEquals("""
                acme-charts/charts.js draw
                acme-charts/lib/zod.min.js zod
                acme-forms/validators.js valid
                app/my widget.js widget
                """, text(modules));
        assertTrue(modules.version().matches("[0-9a-f]{8}"), modules.version());
    }

    @Test
    void version_dependsOnThePathsAndTheContents_notOnTheJars() throws IOException {
        var version = load(jar("a.jar", "acme/a.js", "1", "acme/b.js", "2")).version();

        assertEquals(version, load(jar("b.jar", "acme/b.js", "2"), directory("c", "acme/a.js", "1")).version());
        assertNotEquals(version, load(jar("d.jar", "acme/a.js", "1", "acme/b.js", "3")).version());
        assertNotEquals(version, load(jar("e.jar", "acme/a.js", "1", "acme/c.js", "2")).version());
        assertNotEquals(version, load(jar("f.jar", "acme/a.js", "2", "acme/b.js", "1")).version());
        assertNotEquals(version, load(jar("g.jar", "acme/a.js", "1")).version());
    }

    @Test
    void applicationWithoutModules_hasAVersionToo() throws IOException {
        var modules = load(directory("empty"));

        assertEquals("", text(modules));
        assertEquals("e3b0c442", modules.version());
    }

    @Test
    void sameFileInTwoJars_isOneFile() throws IOException {
        var modules = load(jar("one.jar", "acme/a.js", "1"), jar("two.jar", "acme/a.js", "1"));

        assertEquals("acme/a.js 1\n", text(modules));
    }

    @Test
    void differentFilesWithTheSamePath_areRejected() throws IOException {
        var one = jar("one.jar", "acme/a.js", "1");
        var two = jar("two.jar", "acme/a.js", "2");

        var e = assertThrows(IllegalStateException.class, () -> load(one, two));

        assertEquals("The JavaScript file 'acme/a.js' has different content in two places: "
                     + "jar:" + one + "!/META-INF/obsession/js/acme/a.js and jar:" + two + "!/META-INF/obsession/js/acme/a.js. "
                     + "Give one of the files a different group.", e.getMessage());
    }

    private static ModuleFiles load(URL... places) throws IOException {
        try (var loader = new URLClassLoader(places, null)) {
            return ModuleFiles.load(loader);
        }
    }

    private static String text(ModuleFiles modules) {
        var out = new StringBuilder();
        modules.contents().forEach((file, content) -> out.append(file).append(' ').append(new String(content, StandardCharsets.UTF_8)).append('\n'));

        return out.toString();
    }

    private URL directory(String name, String... files) throws IOException {
        var place = Files.createDirectories(root.resolve(name));
        for (int i = 0; i < files.length; i += 2) {
            var file = place.resolve(ModuleFiles.DIRECTORY + files[i]);
            Files.createDirectories(file.getParent());
            Files.writeString(file, files[i + 1]);
        }

        return place.toUri().toURL();
    }

    private URL jar(String name, String... files) throws IOException {
        var entries = new TreeMap<String, String>();
        for (int i = 0; i < files.length; i += 2) {
            var path = ModuleFiles.DIRECTORY + files[i];
            for (int slash = path.indexOf('/'); slash >= 0; slash = path.indexOf('/', slash + 1)) {
                entries.put(path.substring(0, slash + 1), "");
            }
            entries.put(path, files[i + 1]);
        }

        var file = root.resolve(name);
        try (var out = new JarOutputStream(Files.newOutputStream(file))) {
            for (var entry : entries.entrySet()) {
                out.putNextEntry(new JarEntry(entry.getKey()));
                out.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }

        return file.toUri().toURL();
    }
}
