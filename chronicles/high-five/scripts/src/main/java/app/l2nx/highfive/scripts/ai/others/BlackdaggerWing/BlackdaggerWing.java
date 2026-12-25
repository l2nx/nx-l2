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
package app.l2nx.highfive.scripts.ai.others.BlackdaggerWing;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Sight;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * A raid of Dragon Valley. At half of its health it goes for whoever wounded it so, and shoots at others who come near.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class BlackdaggerWing implements Script {
    private static final int BLACKDAGGER_WING = 25721;
    private static final SkillHolder POWER_STRIKE = new SkillHolder(6833, 1);
    private static final SkillHolder RANGE_MAGIC_ATTACK = new SkillHolder(6834, 1);
    private static final int STRIKES_BEFORE_A_SHOT = 2;
    private static final Duration UNTIL_IT_TURNS = Duration.ofSeconds(10);
    private static final Duration BETWEEN_TURNS = Duration.ofSeconds(30);
    private static final int LEASH = 2500;
    private static final int EAGER = 99999;

    private final NpcAi ai;
    private final Movements movements;
    private final Timers timers;

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    private static final class Fight {
        private boolean wounded;
        private int strikes;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(BLACKDAGGER_WING)
                .attack(this::struck)
                .castFinished(this::countStrikes)
                .sees(this::shootAtStrangers);
    }

    private void struck(Attack attack) {
        final Npc wing = attack.npc();
        if (wing.isDead()) {
            return;
        }
        movements.fetchHome(wing, LEASH);
        final Fight fight = fights.of(wing);
        if (!fight.wounded && (wing.getCurrentHp() < (wing.getMaxHp() * 0.5))) {
            fight.wounded = true;
            final Player enemy = attack.player();
            timers.with(wing, enemy).every(UNTIL_IT_TURNS, BETWEEN_TURNS, () -> ai.attack(wing, enemy, 0));
        }
    }

    private void countStrikes(Cast cast) {
        if (cast.skill().getId() != POWER_STRIKE.getSkillId()) {
            return;
        }
        final Fight fight = fights.of(cast.npc());
        fight.strikes++;
        if (fight.strikes > STRIKES_BEFORE_A_SHOT) {
            ai.cast(cast.npc(), cast.target(), RANGE_MAGIC_ATTACK, EAGER);
            fight.strikes = 0;
        }
    }

    private void shootAtStrangers(Sight sight) {
        final Npc wing = sight.npc();
        if (!fights.of(wing).wounded) {
            return;
        }
        final Creature enemy = ai.enemyOf(wing);
        if ((enemy instanceof Player)
                && (enemy != sight.seen())
                && (ClockBridge.random().nextInt(5) == 0)) {
            ai.cast(wing, sight.seen(), RANGE_MAGIC_ATTACK, EAGER);
        }
    }
}
