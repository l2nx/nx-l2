/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneEnter;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneExit;
import java.util.function.Consumer;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** What a script hears of some zones. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class ZoneHooks {
    private final ScriptRegistration on;
    private final int[] zoneIds;

    /** Each creature that comes in, also one that is teleported there or comes into the world inside. */
    public ZoneHooks enter(Consumer<ZoneVisit> handler) {
        for (int zoneId : zoneIds) {
            on.listenToZone(
                    zoneId,
                    EventType.ON_CREATURE_ZONE_ENTER,
                    "zone enter",
                    (OnCreatureZoneEnter visit) -> handler.accept(new ZoneVisit(visit.creature(), zoneId)));
        }
        return this;
    }

    /** In the pass after it. Who has left the game has no life any more, and no timer runs with that player. */
    public ZoneHooks exit(Consumer<ZoneVisit> handler) {
        for (int zoneId : zoneIds) {
            on.listenToZone(
                    zoneId,
                    EventType.ON_CREATURE_ZONE_EXIT,
                    "zone exit",
                    (OnCreatureZoneExit visit) -> handler.accept(new ZoneVisit(visit.creature(), zoneId)));
        }
        return this;
    }
}
