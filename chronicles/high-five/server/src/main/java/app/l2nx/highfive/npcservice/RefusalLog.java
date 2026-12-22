/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npcservice;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import java.util.HashMap;
import java.util.Map;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;

/** One line a minute for a player and what was refused, or one client fills the disk. */
@Slf4j
public final class RefusalLog {
    private static final ComponentKey<Refusals> REFUSALS = ComponentKey.of(Refusals.class);
    private static final long INTERVAL_MILLIS = 60_000;

    private RefusalLog() {}

    public static void write(Player player, Enum<?> refused, Object subject) {
        Refusals refusals = REFUSALS.get(player);
        if (refusals == null) {
            refusals = new Refusals();
            REFUSALS.attach(player, refusals);
        }
        final long now = ClockBridge.wallMillis();
        final Line last = refusals.lines.get(refused);
        if ((last != null) && ((now - last.writtenAt()) < INTERVAL_MILLIS)) {
            refusals.lines.put(refused, new Line(last.writtenAt(), last.unwritten() + 1));
            return;
        }
        refusals.lines.put(refused, new Line(now, 0));
        log.warn(
                "{} was refused: {}, {}; {} more of these since the line before",
                player,
                refused,
                subject,
                last == null ? 0 : last.unwritten());
    }

    private static final class Refusals {
        private final Map<Enum<?>, Line> lines = new HashMap<>();
    }

    @Builder(toBuilder = true)
    private record Line(long writtenAt, int unwritten) {}
}
