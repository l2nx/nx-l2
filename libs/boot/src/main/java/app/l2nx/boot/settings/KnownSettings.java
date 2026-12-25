/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot.settings;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import org.springframework.boot.configurationmetadata.ConfigurationMetadataProperty;
import org.springframework.boot.configurationmetadata.ConfigurationMetadataRepositoryJsonBuilder;
import org.springframework.boot.context.properties.source.ConfigurationPropertyName;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * Every setting of the server and its libraries, from the metadata each jar carries. A bean would not do: one behind a
 * condition is missing, and its settings with it.
 */
final class KnownSettings {
    private static final String METADATA = "classpath*:META-INF/*spring-configuration-metadata.json";

    private final Set<ConfigurationPropertyName> names = new HashSet<>();
    /** Lists and maps: what stands below them is named by the operator. */
    private final Set<ConfigurationPropertyName> containers = new HashSet<>();

    KnownSettings(ClassLoader classLoader) throws IOException {
        final ConfigurationMetadataRepositoryJsonBuilder read = ConfigurationMetadataRepositoryJsonBuilder.create();
        for (Resource metadata : new PathMatchingResourcePatternResolver(classLoader).getResources(METADATA)) {
            try (InputStream json = metadata.getInputStream()) {
                read.withJsonResource(json);
            }
        }
        for (ConfigurationMetadataProperty property :
                read.build().getAllProperties().values()) {
            final ConfigurationPropertyName name = ConfigurationPropertyName.ofIfValid(property.getId());
            if (name != null) {
                names.add(name);
                if (isContainer(property.getType())) {
                    containers.add(name);
                }
            }
        }
    }

    private static boolean isContainer(String type) {
        return (type != null) && (type.startsWith("java.util.") || type.endsWith("[]"));
    }

    boolean contains(ConfigurationPropertyName name) {
        return names.contains(name) || containers.stream().anyMatch(container -> container.isAncestorOf(name));
    }

    /** @param group such as {@code l2nx.network} */
    boolean hasGroup(ConfigurationPropertyName group) {
        return names.stream().anyMatch(group::isAncestorOf);
    }
}
