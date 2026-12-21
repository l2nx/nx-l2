/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.Loop;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import javax.sql.DataSource;
import net.ttddyy.dsproxy.ExecutionInfo;
import net.ttddyy.dsproxy.QueryInfo;
import net.ttddyy.dsproxy.listener.MethodExecutionContext;
import net.ttddyy.dsproxy.listener.MethodExecutionListener;
import net.ttddyy.dsproxy.listener.QueryExecutionListener;
import net.ttddyy.dsproxy.support.ProxyDataSourceBuilder;

/** Puts a data source behind a proxy that records the JDBC calls and statements of loop threads. */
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

    private final AtomicLong calls = new AtomicLong();
    private final List<String> statements = new CopyOnWriteArrayList<>();

    public DataSource wrap(DataSource dataSource) {
        return ProxyDataSourceBuilder.create(dataSource)
                .methodListener(new Calls())
                .listener(new Statements())
                .build();
    }

    /** Every method a loop thread called on the data source, its connections and statements. */
    public long callsOnLoop() {
        return calls.get();
    }

    public List<String> statementsOnLoop() {
        return List.copyOf(statements);
    }

    private final class Calls implements MethodExecutionListener {
        @Override
        public void beforeMethod(MethodExecutionContext context) {
            if (Loop.current() != null) {
                calls.incrementAndGet();
            }
        }

        @Override
        public void afterMethod(MethodExecutionContext context) {}
    }

    private final class Statements implements QueryExecutionListener {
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
