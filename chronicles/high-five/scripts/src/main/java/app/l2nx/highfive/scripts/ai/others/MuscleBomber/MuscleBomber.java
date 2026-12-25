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
package app.l2nx.highfive.scripts.ai.others.MuscleBomber;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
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
 * A raid of Dragon Valley. At half of its health it calls two assassins a minute against whoever wounded it so, for five minutes.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class MuscleBomber implements Script {
    private static final int MUSCLE_BOMBER = 25724;
    private static final int DRAKOS_ASSASSIN = 22823;
    private static final int ASSASSINS_OF_A_CALL = 1;
    private static final SkillHolder ENHANCE_LEVEL_1 = new SkillHolder(6842, 1);
    private static final SkillHolder ENHANCE_LEVEL_2 = new SkillHolder(6842, 2);
    private static final Duration BETWEEN_CALLS = Duration.ofSeconds(60);
    private static final Duration CALLS_FOR = Duration.ofMinutes(5);
    private static final int LEASH = 2500;
    private static final int EAGER = 99999;

    private final NpcAi ai;
    private final Movements movements;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    private static final class Fight {
        private boolean scratched;
        private boolean wounded;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(MUSCLE_BOMBER).attack(this::struck);
    }

    private void struck(Attack attack) {
        final Npc bomber = attack.npc();
        if (bomber.isDead()) {
            return;
        }
        movements.fetchHome(bomber, LEASH);
        final Fight fight = fights.of(bomber);
        if (!fight.scratched && (bomber.getCurrentHp() < (bomber.getMaxHp() * 0.8))) {
            fight.scratched = true;
            ai.cast(bomber, bomber, ENHANCE_LEVEL_1, EAGER);
        }
        if (!fight.wounded && (bomber.getCurrentHp() < (bomber.getMaxHp() * 0.5))) {
            fight.wounded = true;
            ai.cast(bomber, bomber, ENHANCE_LEVEL_2, EAGER);
            final TimerScope calls = timers.with(bomber, attack.player());
            // First: the call that would be due at the same moment is not made.
            calls.after(CALLS_FOR, calls::cancelAll);
            calls.every(BETWEEN_CALLS, () -> callAssassins(bomber, attack.player()));
        }
    }

    private void callAssassins(Npc bomber, Player enemy) {
        if (bomber.isDead()) {
            return;
        }
        for (int i = 0; i < ASSASSINS_OF_A_CALL; i++) {
            final Location place = new Location(
                    bomber.getX() + ClockBridge.random().nextInt(100),
                    bomber.getY() + ClockBridge.random().nextInt(10),
                    bomber.getZ(),
                    bomber.getHeading());
            ai.attack(spawns.spawn(DRAKOS_ASSASSIN, place), enemy);
        }
    }
}
