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
package app.l2nx.highfive.scripts.ai.others.EmeraldHorn;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * A raid of Dragon Valley. Now and then it reflects attacks: whoever strikes it hard meanwhile bleeds, and when nobody did it storms
 * at its enemy.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class EmeraldHorn implements Script {
    private static final int EMERALD_HORN = 25718;
    private static final SkillHolder REFLECT_ATTACK = new SkillHolder(6823, 1);
    private static final SkillHolder PIERCING_STORM = new SkillHolder(6824, 1);
    private static final SkillHolder BLEED = new SkillHolder(6825, 2);
    private static final int DAMAGE_IT_ANSWERS = 50_000;
    private static final Duration REFLECTS_FOR = Duration.ofSeconds(15);
    private static final int LEASH = 2500;
    private static final int EAGER = 99999;

    private final NpcAi ai;
    private final Movements movements;
    private final Timers timers;

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    private static final class Fight {
        private boolean reflects;
        private int damage;
        /** For good: it storms at nobody any more. */
        private boolean answered;

        private TimerScope untilItStops;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(EMERALD_HORN).attack(this::struck).castFinished(this::reflectNowAndThen);
    }

    private void struck(Attack attack) {
        final Npc horn = attack.npc();
        if (horn.isDead()) {
            return;
        }
        movements.fetchHome(horn, LEASH);
        final Fight fight = fights.of(horn);
        if (fight.reflects && horn.isAffectedBySkill(REFLECT_ATTACK.getSkillId())) {
            fight.damage += attack.damage();
        }
        if (fight.damage > DAMAGE_IT_ANSWERS) {
            ai.cast(horn, attack.player(), BLEED, EAGER);
            fight.damage = 0;
            fight.reflects = false;
            fight.answered = true;
        }
    }

    private void reflectNowAndThen(Cast cast) {
        if (ClockBridge.random().nextInt(5) != 0) {
            return;
        }
        final Npc horn = cast.npc();
        final Fight fight = fights.of(horn);
        fight.damage = 0;
        fight.reflects = true;
        ai.cast(horn, horn, REFLECT_ATTACK, EAGER);
        if ((fight.untilItStops == null) || !fight.untilItStops.isRunning()) {
            fight.untilItStops = timers.with(horn);
            fight.untilItStops.after(REFLECTS_FOR, () -> stopReflecting(horn, fight));
        }
    }

    private void stopReflecting(Npc horn, Fight fight) {
        fight.reflects = false;
        final Creature enemy = ai.enemyOf(horn);
        if (fight.answered || (enemy == null)) {
            return;
        }
        if (enemy.isDead()) {
            ai.forgive(horn, enemy);
        } else {
            ai.cast(horn, enemy, PIERCING_STORM, EAGER);
        }
    }
}
