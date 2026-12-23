/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.PersistenceProperties;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.TimeGauge;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

/** The gauge is published by a loop timer, so a scrape never reads the loop's registrations from its own thread. */
@Component
class WriteBehindSystem implements WorldSystem {
    private static final long GAUGE_MILLIS = 1_000;

    private final AggregateWriter writer;
    private final PersistenceProperties properties;
    private final MeterRegistry registry;
    private volatile long unsavedAgeMillis;

    WriteBehindSystem(AggregateWriter writer, PersistenceProperties properties, MeterRegistry registry) {
        this.writer = writer;
        this.properties = properties;
        this.registry = registry;
        TimeGauge.builder(WriteBehind.UNSAVED_AGE, this, TimeUnit.MILLISECONDS, system -> system.unsavedAgeMillis)
                .description("Age of the oldest change of an aggregate not yet committed")
                .strongReference(true)
                .register(registry);
    }

    @Override
    public void install(Loop loop) {
        final WriteBehind writeBehind = new WriteBehind(
                writer,
                WorldPartition.inFlightAggregates(),
                loop,
                properties.writeBehindInterval(),
                properties.linkedShare(),
                registry);
        WorldPartition.install(writeBehind);
        loop.scheduleAtFixedRate(
                () -> unsavedAgeMillis = writeBehind.unsavedAge().toMillis(),
                GAUGE_MILLIS,
                GAUGE_MILLIS,
                TimeUnit.MILLISECONDS);
    }
}
