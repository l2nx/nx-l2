/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.value;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.engine.core.persistence.EarlierWrites;
import app.l2nx.engine.core.persistence.aggregate.AggregateHolds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.PersistenceProperties;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.query.EntryQueries;
import app.l2nx.engine.core.persistence.query.OwnerQueries;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Metrics;
import java.util.concurrent.Executor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration;
import org.springframework.boot.autoconfigure.task.TaskSchedulingAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Value transactions and write-behind saves need a database; a context without one (a test) starts without them. The
 * submitter and background queries also need a scheduler, to ask again after no answer.
 */
@AutoConfiguration(
        after = {TaskExecutionAutoConfiguration.class, TaskSchedulingAutoConfiguration.class},
        afterName = {
            "org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration",
            "org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration"
        })
@EnableConfigurationProperties(PersistenceProperties.class)
public class PersistenceAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(JdbcTemplate.class)
    public EarlierWrites earlierWrites(JdbcTemplate jdbcTemplate) {
        return new EarlierWrites(jdbcTemplate);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(
            value = {JdbcTemplate.class, PlatformTransactionManager.class},
            name = TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME)
    public ValueTransactions valueTransactions(
            JdbcTemplate jdbcTemplate,
            PlatformTransactionManager transactionManager,
            @Qualifier(TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME) Executor executor,
            GameClock clock,
            ObjectProvider<MeterRegistry> registry) {
        return new JdbcValueTransactions(
                jdbcTemplate,
                transactionManager,
                executor,
                clock.wallClock(),
                registry.getIfAvailable(() -> Metrics.globalRegistry));
    }

    // Declared after valueTransactions: a bean condition sees only the definitions registered before it.
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean({ValueTransactions.class, TaskScheduler.class, AggregateHolds.class})
    public ValueTransactionSubmitter valueTransactionSubmitter(
            ValueTransactions transactions, TaskScheduler scheduler, AggregateHolds holds) {
        return new ValueTransactionSubmitter(transactions, scheduler, holds);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(
            value = TaskScheduler.class,
            name = TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME)
    public BackgroundQueries backgroundQueries(
            @Qualifier(TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME) Executor executor,
            TaskScheduler scheduler) {
        return new BackgroundQueries(executor, scheduler);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(BackgroundQueries.class)
    public EntryQueries entryQueries() {
        return EntryQueries.onOwnThreads();
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(BackgroundQueries.class)
    public OwnerQueries ownerQueries(BackgroundQueries queries) {
        return new OwnerQueries(queries);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(
            value = {JdbcTemplate.class, PlatformTransactionManager.class},
            name = TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME)
    public AggregateWriter aggregateWriter(
            JdbcTemplate jdbcTemplate,
            PlatformTransactionManager transactionManager,
            @Qualifier(TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME) Executor executor,
            ObjectProvider<MeterRegistry> registry) {
        return new AggregateWriter(
                jdbcTemplate, transactionManager, executor, registry.getIfAvailable(() -> Metrics.globalRegistry));
    }
}
