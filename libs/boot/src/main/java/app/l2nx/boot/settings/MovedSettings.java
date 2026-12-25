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
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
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

    /**
     * @param stillRead the files of which only a part has moved: they may stay, the settings that have moved may not
     * @throws MovedFileException when an owner would believe in a setting that nobody reads
     */
    // TODO: stillRead goes with the last .ini file, when each file has moved as a whole.
    public void check(Path folder, Set<String> stillRead) {
        final Map<String, List<String>> files = new TreeMap<>();
        final Map<String, List<String>> lines = new TreeMap<>();
        settings.stream().collect(Collectors.groupingBy(Moved::file)).forEach((file, moved) -> {
            final Path path = folder.resolve(file);
            if (!Files.exists(path)) {
                return;
            }
            final Properties old = read(path);
            if (!stillRead.contains(file)) {
                files.put(path.toString(), changesIn(old, moved));
            } else if (moved.stream().anyMatch(setting -> old.containsKey(setting.key()))) {
                lines.put(path.toString(), linesIn(old, moved));
            }
        });
        if (!files.isEmpty() || !lines.isEmpty()) {
            throw new MovedFileException(files, lines);
        }
    }

    private static Properties read(Path file) {
        final Properties old = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            old.load(reader);
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read " + file, e);
        }
        return old;
    }

    private static List<String> changesIn(Properties old, List<Moved> moved) {
        return moved.stream()
                .filter(setting -> setting.isChangedIn(old) || setting.hasAnotherDefault())
                .map(setting -> lineOf(setting, old))
                .toList();
    }

    private static List<String> linesIn(Properties old, List<Moved> moved) {
        return moved.stream()
                .filter(setting -> old.containsKey(setting.key()))
                .map(setting -> lineOf(setting, old))
                .toList();
    }

    private static String lineOf(Moved setting, Properties old) {
        if (setting.isChangedIn(old)) {
            return setting.with(setting.valueIn(old));
        }
        return setting.hasAnotherDefault()
                ? setting.otherDefault()
                : setting.key() + ": as we shipped it, only delete the line";
    }
}
