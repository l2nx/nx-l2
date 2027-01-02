/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;

/**
 * Settings that had a place in a file of their own before. Such a file is read by nobody now: a server that starts beside
 * it would run with other settings than its owner believes.
 */
public final class MovedSettings {
    private static final Pattern COLUMN = Pattern.compile("\\s*\\|\\s*");
    private static final Pattern PLAIN = Pattern.compile("[\\w./][\\w./, -]*");

    private final List<Moved> settings;

    /**
     * @param shipped the value in the file we gave out
     * @param now the same value as it is written today
     * @param byDefault what a server has that sets nothing: {@code now}, unless we have changed our mind since
     */
    public record Moved(String file, String key, String name, String shipped, String now, String byDefault) {
        private static Moved of(String[] columns) {
            final String now = columns.length > 4 ? columns[4] : columns[3];
            return new Moved(
                    columns[0], columns[1], columns[2], columns[3], now, columns.length > 5 ? columns[5] : now);
        }

        private boolean hasAnotherDefault() {
            return !byDefault.equals(now);
        }

        private String otherDefault() {
            return name + " was " + now + ", is " + byDefault + " now; to keep the old value write " + name + ": "
                    + inYaml(now);
        }

        private boolean isChangedIn(Properties old) {
            return (old.getProperty(key) != null) && !valueIn(old).equalsIgnoreCase(shipped);
        }

        /** A line break as the table writes it. */
        private String valueIn(Properties old) {
            return old.getProperty(key).trim().replace("\n", "\\n");
        }

        private String with(String value) {
            return name + ": " + inYaml(value)
                    + (now.equals(shipped) ? "" : " (was " + key + ", written today like: " + now + ")");
        }
    }

    /** The owner copies it: without quotes {@code 20:00} is the number 1200 and {@code [a-z]} a list. */
    private static String inYaml(String value) {
        if (value.contains("\\n")) {
            return '"' + value.replace("\"", "\\\"") + '"';
        }
        return PLAIN.matcher(value).matches() ? value : "'" + value.replace("'", "''") + "'";
    }

    private MovedSettings(List<Moved> settings) {
        this.settings = settings;
    }

    /** @param resource a line for each setting, with bars between the columns, which are those of {@link Moved} */
    public static MovedSettings read(ClassLoader classLoader, String resource) {
        try (InputStream table = new ClassPathResource(resource, classLoader).getInputStream()) {
            return new MovedSettings(new String(table.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#"))
                    .map(line -> COLUMN.split(line, -1))
                    .map(Moved::of)
                    .toList());
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read " + resource, e);
        }
    }

    public List<Moved> all() {
        return settings;
    }

    /** @throws MovedFileException when an owner would believe in a file that nobody reads */
    public void check(Path folder) {
        final Map<String, List<String>> files = new TreeMap<>();
        settings.stream().collect(Collectors.groupingBy(Moved::file)).forEach((file, moved) -> {
            final Path path = folder.resolve(file);
            if (Files.exists(path)) {
                files.put(path.toString(), changesIn(read(path), moved));
            }
        });
        if (!files.isEmpty()) {
            throw new MovedFileException(files);
        }
    }

    private static Properties read(Path file) {
        final Properties old = new Properties();
        // Of any encoding: the keys are ASCII, and a comment of the owner is not worth a refusal without the reason.
        try (Reader reader = new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8)) {
            old.load(reader);
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read " + file, e);
        }
        return old;
    }

    private static List<String> changesIn(Properties old, List<Moved> moved) {
        return moved.stream()
                .filter(setting -> setting.isChangedIn(old) || setting.hasAnotherDefault())
                .map(setting -> setting.isChangedIn(old) ? setting.with(setting.valueIn(old)) : setting.otherDefault())
                .toList();
    }
}
