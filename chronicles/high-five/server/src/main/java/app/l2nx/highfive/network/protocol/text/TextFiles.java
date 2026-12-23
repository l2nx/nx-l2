/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.text;

import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.reload.Reload;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.stereotype.Component;

/** The texts of {@code data/lang}, all read at the start: a file is never read while the world waits. */
@Component
public class TextFiles implements Reload<Map<String, ReloadableResourceBundleMessageSource>> {
    private static final Pattern FILE = Pattern.compile("(\\w+)_([a-z]{2})\\.properties");

    private static TextFiles instance;

    private Map<String, ReloadableResourceBundleMessageSource> bundles = Map.of();

    TextFiles() {
        instance = this;
    }

    // TODO: the command that reads the files again receives the bean (#41).
    public static TextFiles getInstance() {
        return instance;
    }

    public void load() {
        swap(read());
    }

    @Override
    public Map<String, ReloadableResourceBundleMessageSource> read() {
        return read(ServerConfig.DATAPACK_ROOT.toPath().resolve("data/lang"));
    }

    @Override
    public void swap(Map<String, ReloadableResourceBundleMessageSource> read) {
        bundles = read;
    }

    static Map<String, ReloadableResourceBundleMessageSource> read(Path folder) {
        final Map<String, ReloadableResourceBundleMessageSource> loaded = new HashMap<>();
        try (Stream<Path> files = Files.list(folder)) {
            files.map(file -> FILE.matcher(file.getFileName().toString()))
                    .filter(Matcher::matches)
                    .forEach(file -> load(loaded.computeIfAbsent(file.group(1), name -> bundle(folder, name)), file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Map.copyOf(loaded);
    }

    private static void load(ReloadableResourceBundleMessageSource bundle, MatchResult file) {
        try {
            bundle.getMessage("", null, "", Locale.of(file.group(2)));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(file.group() + ": " + e.getMessage(), e);
        }
    }

    private static ReloadableResourceBundleMessageSource bundle(Path folder, String name) {
        final ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename(folder.resolve(name).toUri().toString());
        source.setDefaultEncoding(StandardCharsets.UTF_8.name());
        // Not the language of the machine the server runs on.
        source.setDefaultLocale(Locale.ENGLISH);
        return source;
    }

    /** @return the text of the language, else the English one, else the key itself */
    String template(String bundle, String key, String language) {
        final ReloadableResourceBundleMessageSource source = bundles.get(bundle);
        // Without arguments Spring leaves the text as it is: its format would swallow an apostrophe.
        return (source == null) ? key : source.getMessage(key, null, key, Locale.of(language));
    }
}
