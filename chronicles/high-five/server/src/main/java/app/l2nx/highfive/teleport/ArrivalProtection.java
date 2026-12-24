/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.IntSupplier;
import lombok.RequiredArgsConstructor;

/** Lasts for the seconds of its setting, or until the player does something. */
@RequiredArgsConstructor
public enum ArrivalProtection {
    /** Monsters leave the player alone, and nothing hurts its summon. */
    SPAWN(() -> PlayerConfig.PLAYER_SPAWN_PROTECTION),
    /** Nothing hurts the player. */
    TELEPORT(() -> PlayerConfig.PLAYER_TELEPORT_PROTECTION);

    private static final ComponentKey<Ends> ENDS = ComponentKey.of(Ends.class);

    private final IntSupplier seconds;

    private static final class Ends {
        private final Map<ArrivalProtection, Long> atMillis = new EnumMap<>(ArrivalProtection.class);
    }

    public void begin(Player player) {
        Ends ends = ENDS.get(player);
        if (ends == null) {
            ends = new Ends();
            ENDS.attach(player, ends);
        }
        ends.atMillis.put(this, ClockBridge.gameMillis() + (seconds.getAsInt() * 1_000L));
    }

    public boolean isOn(Player player) {
        final Ends ends = ENDS.get(player);
        return (ends != null) && (ends.atMillis.getOrDefault(this, 0L) > ClockBridge.gameMillis());
    }

    public void end(Player player) {
        final Ends ends = ENDS.get(player);
        if (ends != null) {
            ends.atMillis.remove(this);
        }
    }
}
