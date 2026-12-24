/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.PassPhase;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.entity.item.instance.LyingItems;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/** Published by the world loop each pass, so a scrape never reads what the loop owns from its own thread. */
@Component
class WorldGauges {
    private volatile int online;
    private volatile int items;
    private volatile int laidDownByPlayers;
    private volatile int leftByMonsters;

    WorldGauges(MeterRegistry registry) {
        Gauge.builder("l2nx.players.online", this, gauges -> gauges.online)
                .description("Players in the world, offline traders included")
                .strongReference(true)
                .register(registry);
        Gauge.builder("l2nx.items.live", this, gauges -> gauges.items)
                .description("Items in memory: in bags, warehouses, refunds, auctions and on the ground")
                .strongReference(true)
                .register(registry);
        Gauge.builder("l2nx.items.ground", this, gauges -> gauges.laidDownByPlayers)
                .tag("from", "player")
                .description("Items on the ground, by who left them there")
                .strongReference(true)
                .register(registry);
        Gauge.builder("l2nx.items.ground", this, gauges -> gauges.leftByMonsters)
                .tag("from", "monster")
                .description("Items on the ground, by who left them there")
                .strongReference(true)
                .register(registry);
    }

    void install(Loop world) {
        world.addHook(PassPhase.FLUSH, (loop, now) -> {
            online = World.getPlayersCount();
            items = LiveItems.size();
            laidDownByPlayers = LyingItems.ofPlayers();
            leftByMonsters = LyingItems.ofMonsters();
        });
    }
}
