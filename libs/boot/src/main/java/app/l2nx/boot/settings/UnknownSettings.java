/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.boot.context.properties.source.ConfigurationPropertyName;
import org.springframework.boot.context.properties.source.ConfigurationPropertySource;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.context.properties.source.IterableConfigurationPropertySource;
import org.springframework.boot.origin.Origin;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

/** Before any bean is made: a misspelt name would leave the default in place without a word. */
public class UnknownSettings implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    private static final ConfigurationPropertyName ROOT = ConfigurationPropertyName.of("l2nx");
    private static final int GROUP = 2;

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        check(context.getEnvironment(), context.getClassLoader());
    }

    static void check(Environment environment, ClassLoader classLoader) {
        final KnownSettings known;
        try {
            known = new KnownSettings(classLoader);
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read the metadata of the settings", e);
        }
        final Set<String> unknown = new LinkedHashSet<>();
        for (ConfigurationPropertySource source : ConfigurationPropertySources.get(environment)) {
            unknownOf(source, known).forEach(unknown::add);
        }
        if (!unknown.isEmpty()) {
            throw new UnknownSettingException(unknown);
        }
    }

    private static Stream<String> unknownOf(ConfigurationPropertySource source, KnownSettings known) {
        if (!(source instanceof IterableConfigurationPropertySource names)) {
            return Stream.empty();
        }
        // The machine may have variables of others that begin alike.
        final boolean ofTheMachine = source.getUnderlyingSource() instanceof SystemEnvironmentPropertySource;
        return names.stream()
                .filter(ROOT::isAncestorOf)
                .filter(name -> !known.contains(name))
                .filter(name -> !ofTheMachine || known.hasGroup(name.chop(GROUP)))
                .map(name -> describe(name, source));
    }

    private static String describe(ConfigurationPropertyName name, ConfigurationPropertySource source) {
        final Origin origin = Origin.from(source.getConfigurationProperty(name));
        return origin == null ? name.toString() : name + " (" + origin + ")";
    }
}
