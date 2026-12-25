/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

import app.l2nx.boot.DefaultsEnvironmentPostProcessor;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.boot.context.properties.bind.BindHandler;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.validation.ValidationBindHandler;
import org.springframework.boot.context.properties.source.ConfigurationPropertyName;
import org.springframework.boot.context.properties.source.ConfigurationPropertySource;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.context.properties.source.IterableConfigurationPropertySource;
import org.springframework.boot.env.OriginTrackedMapPropertySource;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.validation.Validator;

/** All reloadable settings of a server: read together, put in place together. */
@RequiredArgsConstructor
public final class ReloadableSettings {
    private static final ConfigurationPropertyName ROOT = ConfigurationPropertyName.of("l2nx");

    private final List<Setting<?>> settings;
    private final Validator validator;

    /**
     * @param start the settings only a start reads that have changed in the files, by name
     * @param putInPlace changes every setting; nothing in it can fail
     */
    public record Read(ConfigurableEnvironment environment, List<String> start, Runnable putInPlace) {}

    /** @throws RuntimeException when a value is bad; nothing has changed then */
    public Read read(ConfigurableEnvironment environment) {
        final Binder binder = Binder.get(environment);
        final BindHandler checks = new ValidationBindHandler(validator);
        final List<Runnable> read =
                settings.stream().map(setting -> setting.read(binder, checks)).toList();
        return new Read(environment, List.of(), () -> read.forEach(Runnable::run));
    }

    /** Reads the files of the configuration again. @throws RuntimeException as {@link #read}, and for an unknown name */
    public Read readAgain(ConfigurableEnvironment running, ClassLoader classLoader) {
        final ConfigurableEnvironment again = sameButTheFiles(running);
        UnknownSettings.check(again, classLoader);
        return new Read(again, changedForAStart(running, again), read(again).putInPlace());
    }

    private static ConfigurableEnvironment sameButTheFiles(ConfigurableEnvironment running) {
        final ConfigurableEnvironment again = new StandardEnvironment();
        // The command line and the variables of the process, in their order; the files follow them.
        final List<PropertySource<?>> kept = running.getPropertySources().stream()
                .filter(source -> !(source instanceof OriginTrackedMapPropertySource))
                .filter(source -> !ConfigurationPropertySources.isAttachedConfigurationPropertySource(source))
                .toList();
        again.getPropertySources().forEach(source -> again.getPropertySources().remove(source.getName()));
        kept.forEach(again.getPropertySources()::addLast);
        again.setActiveProfiles(running.getActiveProfiles());
        ConfigDataEnvironmentPostProcessor.applyTo(again);
        new DefaultsEnvironmentPostProcessor().postProcessEnvironment(again, null);
        return again;
    }

    private List<String> changedForAStart(ConfigurableEnvironment running, ConfigurableEnvironment again) {
        final TreeSet<String> names = new TreeSet<>();
        Stream.of(running, again).forEach(environment -> {
            for (ConfigurationPropertySource source : ConfigurationPropertySources.get(environment)) {
                if (source instanceof IterableConfigurationPropertySource known) {
                    known.stream()
                            .filter(ROOT::isAncestorOf)
                            .filter(name -> settings.stream()
                                    .map(setting -> ConfigurationPropertyName.of(setting.prefix()))
                                    .noneMatch(group -> group.isAncestorOf(name)))
                            .map(ConfigurationPropertyName::toString)
                            .forEach(names::add);
                }
            }
        });
        return names.stream()
                .filter(name -> !Objects.equals(running.getProperty(name), again.getProperty(name)))
                .toList();
    }
}
