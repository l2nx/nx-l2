/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login.boot;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.DefaultsEnvironmentPostProcessor;
import com.zaxxer.hikari.HikariDataSource;
import java.util.Properties;
import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.liquibase.autoconfigure.LiquibaseAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;

class DatabaseDefaultsTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withInitializer(context -> new DefaultsEnvironmentPostProcessor()
                    .postProcessEnvironment(context.getEnvironment(), new SpringApplication()))
            .withConfiguration(
                    AutoConfigurations.of(DataSourceAutoConfiguration.class, LiquibaseAutoConfiguration.class))
            .withBean(SkippedMigration.class);

    @Nested
    class Pool {
        @Test
        void pool_shouldBoundASilentConnection() {
            runner.run(context -> {
                final Properties actual =
                        context.getBean(HikariDataSource.class).getDataSourceProperties();

                assertThat(actual).containsEntry("socketTimeout", "60").containsEntry("tcpKeepAlive", "true");
            });
        }

        @Test
        void pool_shouldHaveNoPasswordOfItsOwn() {
            runner.run(context -> assertThat(
                            context.getBean(HikariDataSource.class).getPassword())
                    .isNull());
        }
    }

    @Nested
    class Liquibase {
        @Test
        void liquibase_shouldConnectAsTheServerWithoutTheSocketTimeout() {
            runner.withPropertyValues("spring.datasource.password=of-the-operator")
                    .run(context -> {
                        final HikariDataSource pool = context.getBean(HikariDataSource.class);

                        assertThat(context.getBean(SpringLiquibase.class).getDataSource())
                                .isInstanceOfSatisfying(SimpleDriverDataSource.class, actual -> {
                                    assertThat(actual.getUrl()).isEqualTo(pool.getJdbcUrl());
                                    assertThat(actual.getUsername()).isEqualTo("l2nx_login");
                                    assertThat(actual.getPassword()).isEqualTo("of-the-operator");
                                    assertThat(actual.getConnectionProperties()).isNull();
                                });
                    });
        }

        @Test
        void liquibase_shouldHaveNoPasswordEither_whenNoneIsSet() {
            runner.run(context -> assertThat(
                            context.getBean(SpringLiquibase.class).getDataSource())
                    .isInstanceOfSatisfying(
                            SimpleDriverDataSource.class,
                            actual -> assertThat(actual.getPassword()).isEmpty()));
        }
    }

    static class SkippedMigration implements BeanPostProcessor {
        @Override
        public Object postProcessBeforeInitialization(Object bean, String beanName) {
            if (bean instanceof SpringLiquibase liquibase) {
                liquibase.setShouldRun(false);
            }
            return bean;
        }
    }
}
