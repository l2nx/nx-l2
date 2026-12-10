/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.Loop;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.sql.DataSource;
import net.ttddyy.dsproxy.ExecutionInfo;
import net.ttddyy.dsproxy.QueryInfo;
import net.ttddyy.dsproxy.listener.QueryExecutionListener;
import net.ttddyy.dsproxy.support.ProxyDataSourceBuilder;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

/** Puts a data source behind the production proxy that times JDBC calls of loop threads, for tests of other slices. */
public final class JdbcOnLoopProbe {
    private static final StackWalker CALLERS = StackWalker.getInstance();
    private static final List<String> PLUMBING = List.of(
            "java.",
            "jdk.",
            "net.ttddyy.",
            "com.zaxxer.",
            "org.postgresql.",
            "org.springframework.",
            "app.l2nx.highfive.repository.",
            JdbcOnLoopProbe.class.getName());

    private final MeterRegistry registry;
    private final List<String> statements = new CopyOnWriteArrayList<>();

    public JdbcOnLoopProbe(MeterRegistry registry) {
        this.registry = registry;
    }

    public DataSource wrap(DataSource dataSource) {
        final JdbcOnLoopDataSourceProxy proxy = new JdbcOnLoopDataSourceProxy(
                new StaticListableBeanFactory(Map.of("meterRegistry", registry)).getBeanProvider(MeterRegistry.class));
        final DataSource timed = (DataSource) proxy.postProcessAfterInitialization(dataSource, "dataSource");
        return ProxyDataSourceBuilder.create(timed).listener(new Recorder()).build();
    }

    public long callsOnLoop() {
        return registry.find(JdbcOnLoopListener.METER).timers().stream()
                .mapToLong(Timer::count)
                .sum();
    }

    public List<String> statementsOnLoop() {
        return List.copyOf(statements);
    }

    private final class Recorder implements QueryExecutionListener {
        @Override
        public void beforeQuery(ExecutionInfo execInfo, List<QueryInfo> queryInfoList) {}

        @Override
        public void afterQuery(ExecutionInfo execInfo, List<QueryInfo> queryInfoList) {
            if (Loop.current() == null) {
                return;
            }
            final String site = CALLERS.walk(frames -> frames.filter(
                            frame -> PLUMBING.stream().noneMatch(frame.getClassName()::startsWith))
                    .findFirst()
                    .map(frame -> frame.getClassName() + "." + frame.getMethodName() + ":" + frame.getLineNumber())
                    .orElse("unknown"));
            queryInfoList.forEach(query -> statements.add(query.getQuery() + " at " + site));
        }
    }
}
