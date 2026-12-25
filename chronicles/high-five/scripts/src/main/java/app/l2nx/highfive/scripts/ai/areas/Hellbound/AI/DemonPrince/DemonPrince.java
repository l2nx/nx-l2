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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.DemonPrince;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * A raid of Hellbound. It calls six fiends at half of its health and once more at a tenth, and each blow may call six others.
 * A fiend blows itself up after fifteen seconds.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class DemonPrince implements Script {
    private static final int DEMON_PRINCE = 25540;
    private static final int FIEND = 25541;
    private static final SkillHolder ULTIMATE_DEFENSE = new SkillHolder(5044, 2);
    private static final int SELF_DESTRUCTION = 5376;
    private static final int LOWEST_DESTRUCTION = 4;
    private static final Duration A_FIEND_LIVES = Duration.ofSeconds(15);

    private final Casting casting;
    private final Spawns spawns;
    private final Timers timers;

    private final ScriptState<Fight> fights = ScriptState.of(Fight.class, Fight::new);

    private static final class Fight {
        private boolean wounded;
        private boolean dying;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(DEMON_PRINCE).attack(this::struck);
        on.npc(FIEND).spawn(fiend -> timers.with(fiend).after(A_FIEND_LIVES, () -> blowUp(fiend)));
    }

    private void struck(Attack attack) {
        final Npc prince = attack.npc();
        if (prince.isDead()) {
            return;
        }
        final Fight fight = fights.of(prince);
        if (!fight.wounded && (prince.getCurrentHp() < (prince.getMaxHp() * 0.5))) {
            fight.wounded = true;
            casting.cast(prince, ULTIMATE_DEFENSE);
            callFiends(prince);
        } else if (fight.wounded && !fight.dying && (prince.getCurrentHp() < (prince.getMaxHp() * 0.1))) {
            fight.dying = true;
            casting.cast(prince, ULTIMATE_DEFENSE);
            callFiends(prince);
        }
        if (ClockBridge.random().nextInt(1000) < 10) {
            callFiends(prince);
        }
    }

    private void callFiends(Npc prince) {
        callFiend(prince, 200, 0);
        callFiend(prince, -200, 0);
        callFiend(prince, -100, -140);
        callFiend(prince, -100, 140);
        callFiend(prince, 100, -140);
        callFiend(prince, 100, 140);
    }

    private void callFiend(Npc prince, int alongX, int alongY) {
        spawns.spawn(
                FIEND,
                new Location(prince.getX() + alongX, prince.getY() + alongY, prince.getZ()),
                prince.getInstanceId());
    }

    private void blowUp(Npc fiend) {
        if (!fiend.isDead()) {
            casting.cast(
                    fiend,
                    new SkillHolder(
                            SELF_DESTRUCTION,
                            LOWEST_DESTRUCTION + ClockBridge.random().nextInt(3)));
        }
    }
}
