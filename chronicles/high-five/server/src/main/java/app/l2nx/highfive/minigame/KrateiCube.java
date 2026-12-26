/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.minigame;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.krateisCube.KrateiArena;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.world.combat.CreatureDied;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** The arena keeps the list of its players itself and calls {@code enter} / {@code leave} as it changes that list. */
@Component
public class KrateiCube implements PlayerLifecycle {
    private static final ComponentKey<KrateiEntry> KRATEI_ENTRY = ComponentKey.of(KrateiEntry.class);

    public static void enter(Player player, KrateiArena arena) {
        KRATEI_ENTRY.attach(player, new KrateiEntry(arena));
        EventPlayers.register(player);
    }

    public static void leave(Player player) {
        KRATEI_ENTRY.detach(player);
        EventPlayers.unregister(player);
    }

    /** @return {@code null} when the player is not registered */
    public static KrateiArena arenaOf(Player player) {
        final KrateiEntry entry = KRATEI_ENTRY.get(player);
        return entry == null ? null : entry.arena();
    }

    public void countMonster(Player killer) {
        final KrateiArena arena = arenaOf(killer);
        if (arena != null) {
            arena.addPoints(killer, false);
        }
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

    private record KrateiEntry(KrateiArena arena) {}
}
