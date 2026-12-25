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
package app.l2nx.highfive.scripts.ai.areas.CrumaTower.SummonPc;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Cast;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * Two monsters of Cruma Tower that call whoever strikes them from afar to themselves.
 *
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class SummonPc implements Script {
    private static final int PORTA = 20213;
    private static final int PERUM = 20221;
    private static final SkillHolder SUMMON_PC = new SkillHolder(4161, 1);
    private static final int FAR = 300;
    private static final int NEAR = 100;

    private final Casting casting;
    private final Movements movements;
    private final NpcAi ai;

    private final ScriptState<Call> calls = ScriptState.of(Call.class, Call::new);

    private static final class Call {
        private boolean underWay;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(PORTA, PERUM).attack(this::struck).castFinished(this::bring);
    }

    private void struck(Attack attack) {
        final Npc npc = attack.npc();
        final Call call = calls.of(npc);
        final int roll = ClockBridge.random().nextInt(100);
        if (!call.underWay && (roll < chance(npc, attack.player())) && casting.canCast(npc, SUMMON_PC)) {
            call.underWay = true;
            casting.cast(npc, attack.player(), SUMMON_PC);
        }
    }

    private int chance(Npc npc, Player attacker) {
        final double distance = npc.calculateDistance3D(attacker);
        if (distance <= NEAR) {
            return 0;
        }
        return (distance > FAR) || (ai.enemyOf(npc) == attacker) ? 50 : 10;
    }

    private void bring(Cast cast) {
        final Call call = calls.of(cast.npc());
        if (call.underWay
                && (cast.skill().getId() == SUMMON_PC.getSkillId())
                && !cast.npc().isDead()) {
            call.underWay = false;
            movements.teleport(cast.target(), cast.npc().getLocation());
        }
    }
}
