/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.scripts.ai.bosses.QueenShyeed;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.zone.type.EffectZone;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.SavedDates;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;

/**
 * Queen Shyeed strengthens the monsters of her nest. Whoever slays her takes that strength until she returns.
 *
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class QueenShyeed implements Script {
    private static final ServerValue COMES_AT = ServerValue.named("QueenShyeed", "comesAt");
    private static final int SHYEED = 25671;
    private static final Location NEST = new Location(79634, -55428, -6104, 0);

    private static final Duration STAYS = Duration.ofHours(3);
    private static final Duration LONGEST_ABSENCE = Duration.ofHours(24);
    private static final Duration EARLIER_BY_CHANCE = Duration.ofHours(12);

    private static final int STRENGTH_OF_MONSTERS = 200103;
    /** Only shown. */
    private static final int STRENGTH_SHOWN = 200104;

    private static final int STRENGTH_OF_PLAYERS = 200105;

    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;
    private final SavedDates dates;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SHYEED).kill(this::slain);
        on.whenLoaded(() -> {
            if (!dates.resume(COMES_AT, this::comeBack)) {
                comeBack();
            }
        });
    }

    private void comeBack() {
        final Npc queen = spawns.spawn(SHYEED, NEST);
        timers.with(queen).after(STAYS, () -> leave(queen));
        favourPlayers(false);
        favourMonsters(true);
    }

    private void slain(Kill kill) {
        speech.say(kill.npc(), NpcStringId.SHYEED_S_CRY_IS_STEADILY_DYING_DOWN);
        stayAway();
        favourPlayers(true);
    }

    /** Unbeaten: nobody gets her strength. */
    private void leave(Npc queen) {
        if (!queen.isDead()) {
            stayAway();
            spawns.despawn(queen);
        }
    }

    private void stayAway() {
        final int earlier = ClockBridge.random().nextInt((int) EARLIER_BY_CHANCE.toMillis());
        dates.runAt(
                COMES_AT,
                Instant.ofEpochMilli(ClockBridge.wallMillis())
                        .plus(LONGEST_ABSENCE)
                        .minusMillis(earlier),
                this::comeBack);
        favourMonsters(false);
    }

    private static void favourMonsters(boolean on) {
        zone(STRENGTH_OF_MONSTERS).setEnabled(on);
        zone(STRENGTH_SHOWN).setEnabled(on);
    }

    private static void favourPlayers(boolean on) {
        zone(STRENGTH_OF_PLAYERS).setEnabled(on);
    }

    private static EffectZone zone(int id) {
        return ZoneManager.getInstance().getZoneById(id, EffectZone.class);
    }
}
