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
package app.l2nx.highfive.scripts.ai.others.BleedingFly;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * A raid of Dragon Valley. From half of its health on it calls leeches five times, from a quarter on ten times more and faster.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class BleedingFly implements Script {
    private static final int BLEEDING_FLY = 25720;
    private static final int PARASITIC_LEECH = 25734;
    private static final int LEECHES_OF_A_CALL = 2;
    private static final int FARTHEST_LEECH = 150;
    private static final SkillHolder SUMMON_PARASITE_LEECH = new SkillHolder(6832, 1);
    private static final SkillHolder NPC_ACUMEN = new SkillHolder(6915, 3);
    private static final Duration UNTIL_THE_FIRST_CALL = Duration.ofSeconds(1);
    private static final Duration BETWEEN_CALLS = Duration.ofSeconds(140);
    private static final Duration BETWEEN_LAST_CALLS = Duration.ofSeconds(80);
    private static final int LEASH = 2500;
    private static final int EAGER = 99999;

    private final NpcAi ai;
    private final Movements movements;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    private static final class Fight {
        private boolean calls;
        private boolean dying;
        private int callsLeft = 5;
        private int lastCallsLeft = 10;
        private TimerScope untilTheNextCall;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(BLEEDING_FLY).attack(this::struck);
    }

    private void struck(Attack attack) {
        final Npc fly = attack.npc();
        if (fly.isDead()) {
            return;
        }
        movements.fetchHome(fly, LEASH);
        final Fight fight = fights.of(fly);
        if (!fight.calls && (fly.getCurrentHp() < (fly.getMaxHp() * 0.5))) {
            fight.calls = true;
            callAfter(UNTIL_THE_FIRST_CALL, fly, fight);
        }
        if (!fight.dying && (fly.getCurrentHp() < (fly.getMaxHp() * 0.25))) {
            fight.dying = true;
            // The next blow makes it call at once again, unless a call is awaited already.
            fight.calls = false;
            timers.with(fly).after(UNTIL_THE_FIRST_CALL, () -> callForTheLastTimes(fly, fight));
        }
    }

    private void callAfter(Duration time, Npc fly, Fight fight) {
        if ((fight.untilTheNextCall == null) || !fight.untilTheNextCall.isRunning()) {
            fight.untilTheNextCall = timers.with(fly);
            fight.untilTheNextCall.after(time, () -> call(fly, fight));
        }
    }

    private void call(Npc fly, Fight fight) {
        if (fly.isDead() || (fight.callsLeft == 0)) {
            return;
        }
        fight.callsLeft--;
        ai.cast(fly, fly, SUMMON_PARASITE_LEECH, EAGER);
        bringLeeches(fly);
        if (fight.calls) {
            callAfter(BETWEEN_CALLS, fly, fight);
        }
    }

    private void callForTheLastTimes(Npc fly, Fight fight) {
        if (fly.isDead() || (fight.lastCallsLeft == 0)) {
            return;
        }
        fight.lastCallsLeft--;
        ai.cast(fly, fly, SUMMON_PARASITE_LEECH, EAGER);
        ai.cast(fly, fly, NPC_ACUMEN, EAGER);
        bringLeeches(fly);
        timers.with(fly).after(BETWEEN_LAST_CALLS, () -> callForTheLastTimes(fly, fight));
    }

    private void bringLeeches(Npc fly) {
        for (int i = 0; i < LEECHES_OF_A_CALL; i++) {
            spawns.spawn(
                    PARASITIC_LEECH,
                    new Location(
                            fly.getX() + ClockBridge.random().nextInt(FARTHEST_LEECH),
                            fly.getY() + ClockBridge.random().nextInt(FARTHEST_LEECH),
                            fly.getZ(),
                            fly.getHeading()));
        }
    }
}
