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
import java.util.Arrays;
import java.util.Collection;
import java.util.Properties;
import lombok.extern.slf4j.Slf4j;

/**
 * ConfigReader is a utility class that reads and provides access to configuration properties from a file.
 * @author Mobius
 */
@Slf4j
public class ConfigReader {

    private final Properties properties = new Properties();
    private final File file;

    /** Reads in the platform default charset; a missing or unreadable file leaves the reader empty. */
    public ConfigReader(String filePath) {
        file = new File(filePath);

        if (!Files.exists(file.toPath())) {
            log.warn("Configuration file not found: {}", file.getAbsolutePath());
            return;
        }

        try (InputStream input = Files.newInputStream(file.toPath());
                InputStreamReader reader = new InputStreamReader(input, Charset.defaultCharset())) {
            properties.load(reader);
        } catch (IOException e) {
            log.warn("Failed to load configurations from {}: {}", file.getName(), e.getMessage());
        }
    }

    public boolean containsKey(String config) {
        return properties.containsKey(config);
    }

    public String getValue(String config) {
        return properties.getProperty(config);
    }

    public Collection<String> getStringPropertyNames() {
        return properties.stringPropertyNames();
    }

    public boolean getBoolean(String config, boolean defaultValue) {
        final String value = properties.getProperty(config);
        if (value != null) {
            try {
                return Boolean.parseBoolean(value);
            } catch (Exception e) {
                log.warn(
                        "Invalid boolean for config '{}' in file '{}', using default: {}.",
                        config,
                        file.getName(),
                        defaultValue);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
        }

        return defaultValue;
    }

    public byte getByte(String config, byte defaultValue) {
        final String value = properties.getProperty(config);
        if (value != null) {
            try {
                return Byte.parseByte(value);
            } catch (Exception e) {
                log.warn(
                        "Invalid byte for config '{}' in file '{}', using default: {}.",
                        config,
                        file.getName(),
                        defaultValue);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
        }

        return defaultValue;
    }

    public short getShort(String config, short defaultValue) {
        final String value = properties.getProperty(config);
        if (value != null) {
            try {
                return Short.parseShort(value);
            } catch (Exception e) {
                log.warn(
                        "Invalid short for config '{}' in file '{}', using default: {}.",
                        config,
                        file.getName(),
                        defaultValue);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
        }

        return defaultValue;
    }

    public int getInt(String config, int defaultValue) {
        final String value = properties.getProperty(config);
        if (value != null) {
            try {
                return Integer.parseInt(value);
            } catch (Exception e) {
                log.warn(
                        "Invalid int for config '{}' in file '{}', using default: {}.",
                        config,
                        file.getName(),
                        defaultValue);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
        }

        return defaultValue;
    }

    public long getLong(String config, long defaultValue) {
        final String value = properties.getProperty(config);
        if (value != null) {
            try {
                return Long.parseLong(value);
            } catch (Exception e) {
                log.warn(
                        "Invalid long for config '{}' in file '{}', using default: {}.",
                        config,
                        file.getName(),
                        defaultValue);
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

    public float getFloat(String config, float defaultValue) {
        final String value = properties.getProperty(config);
        if (value != null) {
            try {
                return Float.parseFloat(value);
            } catch (Exception e) {
                log.warn(
                        "Invalid float for config '{}' in file '{}', using default: {}.",
                        config,
                        file.getName(),
                        defaultValue);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
        }

        return defaultValue;
    }

    public double getDouble(String config, double defaultValue) {
        final String value = properties.getProperty(config);
        if (value != null) {
            try {
                return Double.parseDouble(value);
            } catch (Exception e) {
                log.warn(
                        "Invalid double for config '{}' in file '{}', using default: {}.",
                        config,
                        file.getName(),
                        defaultValue);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
        }

        return defaultValue;
    }

    public String getString(String config, String defaultValue) {
        final String value = properties.getProperty(config);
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
        final String value = properties.getProperty(config);
        if (value != null) {
            try {
                return Enum.valueOf(clazz, value);
            } catch (Exception e) {
                log.warn(
                        "Invalid enum for config '{}' in file '{}', using default: {}.",
                        config,
                        file.getName(),
                        defaultValue);
            }
        } else {
            log.warn("Config '{}' not found in file '{}', using default: {}.", config, file.getName(), defaultValue);
        }

        return defaultValue;
    }

    /** {@code delimiter} is a regex; an unparsable default yields an empty array. */
    public int[] getIntArray(String config, String delimiter, String defaultValue) {
        final String value = properties.getProperty(config);
        if (value != null) {
            try {
                return Arrays.stream(value.split(delimiter))
                        .map(String::trim)
                        .mapToInt(Integer::parseInt)
                        .toArray();
            } catch (NumberFormatException e) {
                log.warn(
                        "Invalid int array for config '{}' in file '{}', using default values.",
                        config,
                        file.getName());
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
}
