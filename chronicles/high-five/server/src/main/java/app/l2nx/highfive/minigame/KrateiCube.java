/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.krateisCube.KrateiArena;
import app.l2nx.highfive.minigame.model.KrateiEntry;
import org.springframework.stereotype.Component;

/** Which arena of Kratei's Cube a player is registered for. The arena keeps the list of its players itself. */
@Component
public class KrateiCube implements PlayerLifecycle {
    public static void enter(Player player, KrateiArena arena) {
        KrateiEntry.KEY.attach(player, new KrateiEntry(arena));
        player.setRegisteredOnEvent(true);
    }

    public static void leave(Player player) {
        KrateiEntry.KEY.detach(player);
        player.setRegisteredOnEvent(false);
    }

    /** @return {@code null} when the player is not registered */
    public static KrateiArena arenaOf(Player player) {
        final KrateiEntry entry = KrateiEntry.KEY.get(player);
        return entry == null ? null : entry.arena();
    }

    @Override
    public void leaving(Player player) {
        final KrateiArena arena = arenaOf(player);
        if (arena != null) {
            arena.removePlayer(player);
        }
    }
}
