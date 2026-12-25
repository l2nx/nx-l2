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
package app.l2nx.highfive.scripts.ai.others.ShadowSummoner;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Sight;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * A raid of Dragon Valley. At a quarter of its health it calls the demons' banquet for ten minutes: some fight for it, some it eats.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class ShadowSummoner implements Script {
    private static final int SHADOW_SUMMONER = 25722;
    private static final int DEMONS_BANQUET_1 = 25730;
    private static final int DEMONS_BANQUET_2 = 25731;
    private static final SkillHolder SUMMON_SKELETON = new SkillHolder(6835, 1);
    private static final int BESIDE = 150;
    private static final int HATE_OF_THE_BANQUET = 10_000;
    private static final Duration UNTIL_THE_FIRST_CALL = Duration.ofSeconds(1);
    private static final Duration BETWEEN_CALLS = Duration.ofSeconds(30);
    private static final Duration UNTIL_ONE_COMES = Duration.ofSeconds(5);
    private static final Duration CALLS_FOR = Duration.ofMinutes(10);
    private static final int LEASH = 2500;
    private static final int EAGER = 99999;

    private final NpcAi ai;
    private final Movements movements;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    private static final class Fight {
        private boolean calls;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SHADOW_SUMMONER).attack(this::struck).sees(this::eat);
    }

    private void struck(Attack attack) {
        final Npc summoner = attack.npc();
        if (summoner.isDead()) {
            return;
        }
        movements.fetchHome(summoner, LEASH);
        final Fight fight = fights.of(summoner);
        if (fight.calls || (summoner.getCurrentHp() >= (summoner.getMaxHp() * 0.25))) {
            return;
        }
        fight.calls = true;
        final Player enemy = attack.player();
        final TimerScope calls = timers.with(summoner, enemy);
        // First: what would be due at the same moment is not done.
        calls.after(CALLS_FOR, calls::cancelAll);
        calls.every(
                UNTIL_THE_FIRST_CALL, BETWEEN_CALLS, () -> calls.after(UNTIL_ONE_COMES, () -> call(summoner, enemy)));
        calls.every(BETWEEN_CALLS, () -> {
            if (!summoner.isDead()) {
                ai.attack(summoner, enemy, 0);
            }
        });
    }

    private void call(Npc summoner, Player enemy) {
        if (summoner.isDead()) {
            return;
        }
        ai.cast(summoner, summoner, SUMMON_SKELETON, EAGER);
        final Npc guest = spawns.spawn(
                ClockBridge.random().nextInt(2) == 0 ? DEMONS_BANQUET_1 : DEMONS_BANQUET_2,
                new Location(
                        summoner.getX() + BESIDE, summoner.getY() + BESIDE, summoner.getZ(), summoner.getHeading()));
        ai.attack(guest, enemy, HATE_OF_THE_BANQUET);
    }

    private void eat(Sight sight) {
        if (sight.seen().getId() == DEMONS_BANQUET_2) {
            ai.forgetHate(sight.npc());
            ai.attack(sight.npc(), sight.seen(), EAGER);
        }
    }
}
