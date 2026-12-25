/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;

/**
 * Settings that had a place in a file of their own before. Such a file is read by nobody now: a server that starts beside
 * it would run with other settings than its owner believes.
 */
public final class MovedSettings {
    private static final int COLUMNS = 4;

    private final List<Moved> settings;

    /** @param shipped the value in the file we gave out */
    public record Moved(String file, String key, String name, String shipped) {}

    private MovedSettings(List<Moved> settings) {
        this.settings = settings;
    }

    /** @param resource a line for each setting: file;old key;new name;value we shipped */
    public static MovedSettings read(ClassLoader classLoader, String resource) {
        try (InputStream table = new ClassPathResource(resource, classLoader).getInputStream()) {
            return new MovedSettings(new String(table.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .map(line -> line.split(";", COLUMNS))
                    .map(line -> new Moved(line[0], line[1], line[2], line[3]))
                    .toList());
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read " + resource, e);
        }
    }

    public List<Moved> all() {
        return settings;
    }

    /** @throws MovedFileException when one of the files still lies in the folder */
    public void check(Path folder) {
        final Map<String, List<String>> found = new TreeMap<>();
        settings.stream().collect(Collectors.groupingBy(Moved::file)).forEach((file, moved) -> {
            final Path old = folder.resolve(file);
            if (Files.exists(old)) {
                found.put(old.toString(), changesIn(old, moved));
            }
        });
        if (!found.isEmpty()) {
            throw new MovedFileException(found);
        }
    }

    private static List<String> changesIn(Path file, List<Moved> moved) {
        final Properties old = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            old.load(reader);
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read " + file, e);
        }
        final List<String> changes = new ArrayList<>();
        for (Moved setting : moved) {
            final String value = old.getProperty(setting.key());
            if ((value != null) && !value.trim().equalsIgnoreCase(setting.shipped())) {
                changes.add(setting.name() + ": " + value.trim());
            }
        }
        return changes;
    }
}
