package ua.danyazero.obsession.spring;

import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.web.util.UriUtils;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

final class ModuleFiles {

    static final String DIRECTORY = "META-INF/obsession/js/";

    private final Map<String, byte[]> contents;
    private final String version;

    private ModuleFiles(SortedMap<String, byte[]> contents) {
        this.contents = Collections.unmodifiableSortedMap(contents);
        this.version = versionOf(contents);
    }

    Map<String, byte[]> contents() {
        return contents;
    }

    String version() {
        return version;
    }

    static ModuleFiles load(ClassLoader loader) throws IOException {
        var contents = new TreeMap<String, byte[]>();
        var sources = new HashMap<String, URL>();
        for (var resource : new PathMatchingResourcePatternResolver(loader).getResources("classpath*:" + DIRECTORY + "**")) {
            var url = resource.getURL();
            var file = fileOf(url);
            if (file.isEmpty() || file.endsWith("/")) continue;

            var content = resource.getContentAsByteArray();
            var other = contents.putIfAbsent(file, content);
            if (other != null && !Arrays.equals(other, content)) {
                throw new IllegalStateException("The JavaScript file '" + file + "' has different content in two places: "
                                                + sources.get(file) + " and " + url + ". Give one of the files a different group.");
            }
            sources.putIfAbsent(file, url);
        }

        return new ModuleFiles(contents);
    }

    private static String fileOf(URL url) {
        var path = url.toString();

        return UriUtils.decode(path.substring(path.lastIndexOf(DIRECTORY) + DIRECTORY.length()), StandardCharsets.UTF_8);
    }

    private static String versionOf(SortedMap<String, byte[]> contents) {
        var all = sha256();
        contents.forEach((file, content) -> {
            all.update(sha256().digest(file.getBytes(StandardCharsets.UTF_8)));
            all.update(sha256().digest(content));
        });

        return HexFormat.of().formatHex(all.digest()).substring(0, 8);
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
