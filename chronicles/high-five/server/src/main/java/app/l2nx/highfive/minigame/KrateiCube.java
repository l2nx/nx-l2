/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.krateisCube.KrateiArena;
import app.l2nx.highfive.world.combat.CreatureDied;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Which arena of Kratei's Cube a player is registered for. The arena keeps the list of its players itself. */
@Component
public class KrateiCube implements PlayerLifecycle {
    private static final ComponentKey<KrateiEntry> KRATEI_ENTRY = ComponentKey.of(KrateiEntry.class);

    public static void enter(Player player, KrateiArena arena) {
        KRATEI_ENTRY.attach(player, new KrateiEntry(arena));
        player.setRegisteredOnEvent(true);
    }

    public static void leave(Player player) {
        KRATEI_ENTRY.detach(player);
        player.setRegisteredOnEvent(false);
    }

    /** @return {@code null} when the player is not registered */
    public static KrateiArena arenaOf(Player player) {
        final KrateiEntry entry = KRATEI_ENTRY.get(player);
        return entry == null ? null : entry.arena();
    }

    @Override
    public void leaving(Player player) {
        final KrateiArena arena = arenaOf(player);
        if (arena != null) {
            arena.removePlayer(player);
        }
    }

    @EventListener
    void on(CreatureDied death) {
        if (!(death.creature() instanceof Player player)) {
            return;
        }
        final KrateiArena arena = arenaOf(player);
        if (arena == null) {
            return;
        }
        arena.setRespawnTask(player);
        final Creature killer = death.killer();
        if ((killer != null) && killer.isPlayable()) {
            final Player winner = killer.controller();
            final KrateiArena arenaOfWinner = winner == null ? null : arenaOf(winner);
            if (arenaOfWinner != null) {
                arenaOfWinner.addPoints(winner, true);
            }
        }
    }

    /** The arena of Kratei's Cube a player is registered for, until the match ends or the player leaves it. */
    private record KrateiEntry(KrateiArena arena) {}
}
