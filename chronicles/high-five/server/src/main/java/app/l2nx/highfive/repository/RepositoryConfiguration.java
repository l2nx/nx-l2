/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository;

import app.l2nx.engine.core.persistence.InstantConverters;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;
import org.springframework.data.jdbc.core.convert.JdbcCustomConversions;
import org.springframework.data.jdbc.core.dialect.JdbcDialect;
import org.springframework.data.jdbc.repository.config.EnableJdbcRepositories;
import org.springframework.data.jdbc.repository.config.JdbcConfiguration;

/** Boot looks for Spring Data repositories under the application's package only, which is the boot module's. */
@Configuration(proxyBeanMethods = false)
@EnableJdbcRepositories(
        basePackages = "app.l2nx.highfive",
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
class RepositoryConfiguration {
    @Bean
    JdbcCustomConversions jdbcCustomConversions(JdbcDialect dialect) {
        return JdbcConfiguration.createCustomConversions(dialect, InstantConverters.all());
    }
}
