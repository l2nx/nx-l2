/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.altar;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.raidboss.RaidBossSettings;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.scripts.quests.QuietStay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** Lets one boss be called: there is never a second one, and none for a time after its death. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class BossCalls {
    private static final Duration LONGEST_QUIET = Duration.ofMinutes(20);
    private static final Duration LEAST_ABSENCE = Duration.ofHours(12);
    private static final Duration LONGEST_ABSENCE = Duration.ofHours(36);

    private final AltarBoss boss;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;
    private final CalledNpc called = new CalledNpc();

    /** Whether it is there, or dead and not to come again yet. */
    boolean isTaken() {
        return called.isThere() || (boss.comesAt().get() > ClockBridge.wallMillis());
    }

    /** Only while it is not taken. */
    void call(Player caller, Runnable whenItHasLeft) {
        final Npc npc = spawns.spawn(boss.npcId(), boss.place());
        called.set(npc, caller);
        speech.say(npc, boss.greeting());
        if (boss.staysUntilKilled()) {
            timers.with(npc).after(LONGEST_QUIET, () -> {
                if (!npc.isDead()) {
                    speech.say(npc, boss.farewell());
                }
            });
            return;
        }
        QuietStay.begin(npc, LONGEST_QUIET, timers, npc::isInCombat, () -> {
            speech.say(npc, boss.farewell());
            spawns.despawn(npc);
            whenItHasLeft.run();
        });
    }

    /** For a death at this moment. */
    static Instant drawReturn() {
        final RaidBossSettings.Respawn respawn = GameSettings.RAID_BOSS.get().respawn();
        final long least = (long) (LEAST_ABSENCE.toMillis() * respawn.shortest());
        final long longest = (long) (LONGEST_ABSENCE.toMillis() * respawn.longest());
        final long absence = ClockBridge.random().nextLong(least, Math.max(least, longest) + 1);
        return Instant.ofEpochMilli(ClockBridge.wallMillis() + absence);
    }
}
