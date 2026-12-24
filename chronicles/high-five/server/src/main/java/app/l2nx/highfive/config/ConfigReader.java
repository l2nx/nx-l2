/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.config;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;

/**
 * ConfigReader is a utility class that reads and provides access to configuration properties from a file.
 * @author Mobius
 */
@Slf4j
public class ConfigReader {

    /** The files of a reload, read off the loop beforehand; {@code null} at the start, which reads the disk. */
    private static Map<Path, Properties> reloaded;

    private static String lastAsked;

    private final Properties properties;
    private final File file;

    /** Reads in the platform default charset; at the start a missing or unreadable file leaves the reader empty. */
    public ConfigReader(String filePath) {
        file = new File(filePath);
        properties = reloaded == null ? readOrEmpty(file) : reloaded.get(key(file));
        if (properties == null) {
            throw new BadSettingException(file.getName() + ": there is no such file");
        }
    }

    /** World loop only: every reader made by {@code load} takes its file from {@code files} and refuses a bad value. */
    static void reload(Map<Path, Properties> files, Runnable load) {
        reloaded = files;
        try {
            load.run();
        } finally {
            reloaded = null;
        }
    }

    static Path key(File file) {
        return file.toPath().toAbsolutePath().normalize();
    }

    static Properties read(File file) throws IOException {
        final Properties read = new Properties();
        try (InputStream input = Files.newInputStream(file.toPath());
                InputStreamReader reader = new InputStreamReader(input, Charset.defaultCharset())) {
            read.load(reader);
        }
        return read;
    }

    private static Properties readOrEmpty(File file) {
        if (!file.exists()) {
            log.warn("Configuration file not found: {}", file.getAbsolutePath());
            return new Properties();
        }
        try {
            return read(file);
        } catch (IOException e) {
            log.warn("Failed to load configurations from {}: {}", file.getName(), e.getMessage());
            return new Properties();
        }
    }

    /** A bad value leaves the default at the start; a reload is refused for it. */
    public void badValue(String config, String value) {
        if (reloaded != null) {
            throw new BadSettingException(
                    "%s in %s: the value '%s' is not valid".formatted(config, file.getName(), value));
        }
        log.warn("Config '{}' in file '{}' has an invalid value '{}', it is ignored.", config, file.getName(), value);
    }

    /** The setting read last: a settings class that parses a value by itself does it right after asking for it. */
    static String lastAsked() {
        return lastAsked;
    }

    private String value(String config) {
        if (reloaded != null) {
            lastAsked = config + " in " + file.getName();
        }
        return properties.getProperty(config);
    }

    public boolean containsKey(String config) {
        return properties.containsKey(config);
    }

    public String getValue(String config) {
        return value(config);
    }

    public Collection<String> getStringPropertyNames() {
        return properties.stringPropertyNames();
    }

    public boolean getBoolean(String config, boolean defaultValue) {
        final String value = value(config);
        if (value == null) {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
            return defaultValue;
        }

        // A space after the value is kept by Properties, and "True " would mean false.
        final String trimmed = value.trim();
        if (!trimmed.equalsIgnoreCase("true") && !trimmed.equalsIgnoreCase("false")) {
            badValue(config, value);
            return defaultValue;
        }
        return Boolean.parseBoolean(trimmed);
    }

    public byte getByte(String config, byte defaultValue) {
        final String value = value(config);
        if (value != null) {
            try {
                return Byte.parseByte(value);
            } catch (Exception e) {
                badValue(config, value);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
        }

        return defaultValue;
    }

    public short getShort(String config, short defaultValue) {
        final String value = value(config);
        if (value != null) {
            try {
                return Short.parseShort(value);
            } catch (Exception e) {
                badValue(config, value);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
        }

        return defaultValue;
    }

    public int getInt(String config, int defaultValue) {
        final String value = value(config);
        if (value != null) {
            try {
                return Integer.parseInt(value);
            } catch (Exception e) {
                badValue(config, value);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
        }

        return defaultValue;
    }

    public long getLong(String config, long defaultValue) {
        final String value = value(config);
        if (value != null) {
            try {
                return Long.parseLong(value);
            } catch (Exception e) {
                badValue(config, value);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
        }

        return defaultValue;
    }

    /** Fails startup with {@link IllegalStateException} on a zero or negative value. */
    public int getPositiveInt(String config, int defaultValue) {
        return (int) requirePositive(config, getInt(config, defaultValue));
    }

    /** Fails startup with {@link IllegalStateException} on a zero or negative value. */
    public long getPositiveLong(String config, long defaultValue) {
        return requirePositive(config, getLong(config, defaultValue));
    }

    private long requirePositive(String config, long value) {
        if (value <= 0) {
            throw new IllegalStateException(
                    "Config '" + config + "' in file '" + file.getName() + "' must be positive, was " + value);
        }

        return value;
    }

    /** Fails startup with {@link IllegalStateException} unless the first value is below the second. */
    public void requireBelow(String lower, int lowerValue, String upper, int upperValue) {
        if (lowerValue >= upperValue) {
            throw new IllegalStateException("Config '" + lower + "' in file '" + file.getName() + "' must be below '"
                    + upper + "', was " + lowerValue + " and " + upperValue);
        }
    }

    public float getFloat(String config, float defaultValue) {
        final String value = value(config);
        if (value != null) {
            try {
                return Float.parseFloat(value);
            } catch (Exception e) {
                badValue(config, value);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
        }

        return defaultValue;
    }

    public double getDouble(String config, double defaultValue) {
        final String value = value(config);
        if (value != null) {
            try {
                return Double.parseDouble(value);
            } catch (Exception e) {
                badValue(config, value);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
        }

        return defaultValue;
    }

    public String getString(String config, String defaultValue) {
        final String value = value(config);
        if (value == null) {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
            return defaultValue;
        }

        return value;
    }

    /** Fails startup with {@link IllegalStateException} on a blank value. */
    public String getNonBlankString(String config, String defaultValue) {
        final String value = getString(config, defaultValue).strip();
        if (value.isEmpty()) {
            throw new IllegalStateException(
                    "Config '" + config + "' in file '" + file.getName() + "' must not be blank");
        }

        return value;
    }

    public <T extends Enum<T>> T getEnum(String config, Class<T> clazz, T defaultValue) {
        final String value = value(config);
        if (value != null) {
            try {
                return Enum.valueOf(clazz, value);
            } catch (Exception e) {
                badValue(config, value);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
        }

        return defaultValue;
    }

    /** {@code delimiter} is a regex; an unparsable default yields an empty array. */
    public int[] getIntArray(String config, String delimiter, String defaultValue) {
        final String value = value(config);
        if (value != null) {
            try {
                return Arrays.stream(value.split(delimiter))
                        .map(String::trim)
                        .mapToInt(Integer::parseInt)
                        .toArray();
            } catch (NumberFormatException e) {
                badValue(config, value);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default values.", config, file.getName());
        }

        try {
            return Arrays.stream(defaultValue.split(delimiter))
                    .map(String::trim)
                    .mapToInt(Integer::parseInt)
                    .toArray();
        } catch (NumberFormatException e) {
            log.warn("Invalid default values for config '{}' in file '{}', using empty array.", config, file.getName());
        }

        return new int[0];
    }

    /** {@code id,value;id,value}: a bad pair is skipped at the start and refuses a reload. */
    public <V> Map<Integer, V> getById(String config, Function<String, V> parser) {
        final Map<Integer, V> values = new HashMap<>();
        for (String pair : getString(config, "").split(";")) {
            final String[] parts = pair.split(",");
            if (pair.isBlank()) {
                continue;
            }
            if (parts.length != 2) {
                badValue(config, pair);
                continue;
            }
            try {
                values.put(Integer.valueOf(parts[0].trim()), parser.apply(parts[1].trim()));
            } catch (NumberFormatException e) {
                badValue(config, pair);
            }
        }
        return values;
    }

    /** Names the setting, for the game master who asked for the reload. */
    static final class BadSettingException extends IllegalArgumentException {
        BadSettingException(String message) {
            super(message);
        }
    }
}
