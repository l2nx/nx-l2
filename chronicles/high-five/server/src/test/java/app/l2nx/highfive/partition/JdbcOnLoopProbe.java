/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

/** Puts a data source behind the production proxy that times JDBC calls of loop threads, for tests of other slices. */
public final class JdbcOnLoopProbe {
    private final MeterRegistry registry;

    public JdbcOnLoopProbe(MeterRegistry registry) {
        this.registry = registry;
    }

    public DataSource wrap(DataSource dataSource) {
        final JdbcOnLoopDataSourceProxy proxy = new JdbcOnLoopDataSourceProxy(
                new StaticListableBeanFactory(Map.of("meterRegistry", registry)).getBeanProvider(MeterRegistry.class));
        return (DataSource) proxy.postProcessAfterInitialization(dataSource, "dataSource");
    }

    public long callsOnLoop() {
        return registry.find(JdbcOnLoopListener.METER).timers().stream()
                .mapToLong(Timer::count)
                .sum();
    }
}
