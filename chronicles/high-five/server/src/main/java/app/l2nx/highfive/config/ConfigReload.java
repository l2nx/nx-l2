/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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

import app.l2nx.highfive.config.ConfigLoader.Settings;
import app.l2nx.highfive.config.custom.DualboxCheckConfig;
import app.l2nx.highfive.reload.Reload;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The settings are static fields of many classes, so there is no single thing to swap: one pass of the loop assigns all
 * of them, and puts the old values back when any of the new ones is bad.
 */
@RequiredArgsConstructor
public class ConfigReload implements Reload<ConfigFiles> {
    private static final Path FOLDER = Path.of("config");

    private final List<Settings> settings;

    /** What the last reload has found changed and cannot change while the server runs. */
    @Getter
    private List<String> needsAStart = List.of();

    @Override
    public ConfigFiles read() throws IOException {
        // The first access to a field by reflection is slow: made here, it does not hold the pass that swaps.
        fields();
        final Map<Path, Properties> files = new HashMap<>();
        try (Stream<Path> found = Files.walk(FOLDER)) {
            for (Path path :
                    found.filter(file -> file.toString().endsWith(".ini")).toList()) {
                files.put(ConfigReader.key(path.toFile()), read(path.toFile()));
            }
        }
        return new ConfigFiles(
                files, ServerConfig.readChatFilter(), DualboxCheckConfig.readWhitelist(true), GameSettings.readAgain());
    }

    private static Properties read(File file) throws IOException {
        try {
            return ConfigReader.read(file);
        } catch (IllegalArgumentException | IOException e) {
            throw new IOException(file.getName() + ": " + e.getMessage(), e);
        }
    }

    @Override
    public void swap(ConfigFiles files) {
        final Map<Field, Object> before = fields();
        try {
            ConfigReader.reload(files.settings(), () -> {
                ServerConfig.loadSettings();
                settings.forEach(one -> one.load().run());
            });
            ServerConfig.FILTER_LIST = files.chatFilter();
            DualboxCheckConfig.DUALBOX_CHECK_WHITELIST = files.dualboxAddresses();
            ConfigLoader.checkItemTemplates();
            // Last, since nothing puts it back: it has been read and checked, and cannot fail.
            files.moved().putInPlace().run();
            needsAStart = files.moved().start();
        } catch (ConfigReader.BadSettingException | IllegalStateException e) {
            restore(before);
            throw e;
        } catch (RuntimeException e) {
            restore(before);
            throw new IllegalArgumentException(ConfigReader.lastAsked() + ": " + e.getMessage(), e);
        }
    }

    Map<Field, Object> fields() {
        final Map<Field, Object> values = new HashMap<>();
        Stream.concat(Stream.of(ServerConfig.class), settings.stream().map(Settings::type))
                .flatMap(type -> Stream.of(type.getDeclaredFields()))
                .filter(field -> Modifier.isStatic(field.getModifiers()) && !Modifier.isFinal(field.getModifiers()))
                .forEach(field -> values.put(field, get(field)));
        return values;
    }

    static Object get(Field field) {
        try {
            field.setAccessible(true);
            return field.get(null);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static void restore(Map<Field, Object> before) {
        before.forEach((field, value) -> {
            try {
                field.set(null, value);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        });
    }
}
