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
package app.l2nx.highfive.scripts.ai.areas.DragonValley.LairOfAntharas;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Approach;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * The guards of the lair of Antharas keep to their posts, and in place of a dragon knight a stronger one may rise.
 *
 * @author St3eT, UnAfraid
 */
@RequiredArgsConstructor
public final class LairOfAntharas implements Script {
    private static final int KNORIKS = 22857;
    private static final int KNIGHT = 22844;
    private static final int STRONGER_KNIGHT = 22845;
    private static final int ELITE_KNIGHT = 22846;
    private static final int[] GUARDS = {22852, 22853};
    private static final int CHANCE_TO_RISE = 69;
    private static final int CHANCE_TO_CALL = 60;
    private static final int CHANCE_OF_THE_LAST_CALL = 50;
    private static final Duration BETWEEN_LOOKS = Duration.ofSeconds(10);
    private static final int LEASH = 10;

    private final Death death;
    private final Movements movements;
    private final NpcAi ai;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final ScriptState<Voice> voices = ScriptState.of(Voice.class, Voice::new);

    private static final class Voice {
        private boolean isSilent;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(KNORIKS).aggroRange(this::warn);
        on.npc(KNIGHT)
                .spawn(this::answerAtOnce)
                .kill(kill -> rise(
                        kill, STRONGER_KNIGHT, NpcStringId.THOSE_WHO_SET_FOOT_IN_THIS_PLACE_SHALL_NOT_LEAVE_ALIVE));
        on.npc(STRONGER_KNIGHT)
                .spawn(this::answerAtOnce)
                .kill(kill -> rise(kill, ELITE_KNIGHT, NpcStringId.IF_YOU_WISH_TO_SEE_HELL_I_WILL_GRANT_YOU_YOUR_WISH));
        on.npc(GUARDS).spawn(this::keepThePost);
    }

    /** The next knight stands up while the former falls. */
    private void answerAtOnce(Npc knight) {
        death.tellOfTheKillAfter(knight, Duration.ZERO);
    }

    private void rise(Kill kill, int knightId, NpcStringId line) {
        if (ClockBridge.random().nextInt(100) >= CHANCE_TO_RISE) {
            return;
        }
        final Npc knight = spawns.spawn(knightId, kill.npc().getLocation(), 0, false, true);
        spawns.despawn(kill.npc());
        speech.shout(knight, line);
        ai.attack(knight, kill.player());
    }

    private void keepThePost(Npc guard) {
        death.tellOfTheKillAfter(guard, Duration.ZERO);
        ai.letWander(guard, false);
        timers.with(guard).every(BETWEEN_LOOKS, () -> {
            if (guard.isDead() || guard.isInCombat()) {
                return;
            }
            if (guard.calculateDistance2D(guard.getSpawn().getLocation()) > LEASH) {
                movements.goHome(guard);
            } else if (guard.getHeading() != guard.getSpawn().getHeading()) {
                movements.turn(guard, guard.getSpawn().getHeading());
            }
        });
    }

    private void warn(Approach approach) {
        final Voice voice = voices.of(approach.npc());
        final RandomGenerator random = ClockBridge.random();
        if (voice.isSilent || (random.nextInt(100) >= CHANCE_TO_CALL)) {
            return;
        }
        voice.isSilent = random.nextInt(100) < CHANCE_OF_THE_LAST_CALL;
        speech.shout(
                approach.npc(),
                NpcStringId
                        .WHO_S_THERE_IF_YOU_DISTURB_THE_TEMPER_OF_THE_GREAT_LAND_DRAGON_ANTHARAS_I_WILL_NEVER_FORGIVE_YOU);
    }
}
