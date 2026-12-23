/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.item;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.PassPhase;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.partition.WorldSystem;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/** Published by the world loop each pass, so a scrape never reads the registry from its own thread. */
@Component
class LiveItemsGauge implements WorldSystem {
    private volatile int live;

    LiveItemsGauge(MeterRegistry registry) {
        Gauge.builder("l2nx.items.live", this, gauge -> gauge.live)
                .description("Items in memory: in bags, warehouses, refunds, auctions and on the ground")
                .strongReference(true)
                .register(registry);
    }

    @Override
    public void install(Loop world) {
        world.addHook(PassPhase.FLUSH, (loop, now) -> live = LiveItems.size());
    }
}
