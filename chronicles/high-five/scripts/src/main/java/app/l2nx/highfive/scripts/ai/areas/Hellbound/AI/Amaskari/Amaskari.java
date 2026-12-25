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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Amaskari;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * A torturer of Hellbound that grows stronger with each prisoner killed beside it. Those that outlive it are free.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class Amaskari implements Script {
    private static final int AMASKARI = 22449;
    private static final int PRISONER = 22450;
    private static final int RAGE = 4632;
    private static final int HIGHEST_RAGE = 3;
    private static final int TRUST_FOR_A_PRISONER = 30;
    private static final Duration IT_IS_INVULNERABLE = Duration.ofSeconds(10);

    private final Speech speech;
    private final Casting casting;
    private final NpcAi ai;
    private final Death death;
    private final Spawns spawns;
    private final Hellbound hellbound;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(AMASKARI).attack(this::drainPrisoners).kill(kill -> freePrisoners(kill.npc()));
        on.npc(PRISONER)
                .spawn(prisoner -> complainAfter(prisoner, ClockBridge.random().nextInt(3) + 1))
                .kill(kill -> enrage(spawns.leaderOf(kill.npc())));
    }

    private void drainPrisoners(Attack attack) {
        final Npc amaskari = attack.npc();
        if (ClockBridge.random().nextInt(1000) >= 25) {
            return;
        }
        speech.say(amaskari, NpcStringId.I_LL_MAKE_EVERYONE_FEEL_THE_SAME_SUFFERING_AS_ME);
        for (Npc prisoner : spawns.minionsOf(amaskari)) {
            if (!prisoner.isDead() && (ClockBridge.random().nextInt(10) == 0)) {
                speech.say(prisoner, NpcStringId.AHH_MY_LIFE_IS_BEING_DRAINED_OUT);
                Health.setHp(prisoner, prisoner.getCurrentHp() * 0.8);
            }
        }
    }

    private void freePrisoners(Npc amaskari) {
        for (Npc prisoner : spawns.minionsOf(amaskari)) {
            if (!prisoner.isDead()) {
                if (ClockBridge.random().nextInt(1000) > 300) {
                    speech.say(prisoner, NpcStringId.THANK_YOU_FOR_SAVING_ME);
                }
                hellbound.addTrust(TRUST_FOR_A_PRISONER);
                spawns.despawn(prisoner);
            }
        }
    }

    private void enrage(Npc amaskari) {
        if ((amaskari == null) || amaskari.isDead()) {
            return;
        }
        speech.say(amaskari, NpcStringId.HA_HA_YES_DIE_SLOWLY_WRITHING_IN_PAIN_AND_AGONY);
        final int rage = casting.levelOn(amaskari, RAGE);
        if ((rage == HIGHEST_RAGE) && amaskari.isInvul()) {
            Health.giveHp(amaskari, amaskari.getCurrentHp() / 5);
            return;
        }
        ai.forgetHate(amaskari);
        if (rage < HIGHEST_RAGE) {
            casting.cast(amaskari, new SkillHolder(RAGE, rage + 1));
            return;
        }
        speech.say(amaskari, NpcStringId.SOMETHING_IS_BURNING_INSIDE_MY_BODY);
        death.prevent(amaskari);
        timers.with(amaskari).after(IT_IS_INVULNERABLE, () -> {
            speech.say(amaskari, NpcStringId.MORE_NEED_MORE_SEVERE_PAIN);
            ai.forgetHate(amaskari);
            death.allow(amaskari);
        });
    }

    private void complainAfter(Npc prisoner, int halfMinutes) {
        timers.with(prisoner).after(Duration.ofSeconds(30L * halfMinutes), () -> {
            if (prisoner.isDead()) {
                return;
            }
            if (ClockBridge.random().nextInt(100) > 20) {
                speech.say(prisoner, NpcStringId.IT_WILL_KILL_EVERYONE);
            } else if (ClockBridge.random().nextInt(100) > 40) {
                speech.say(prisoner, NpcStringId.EEEK_I_FEEL_SICK_YOW);
            }
            complainAfter(prisoner, ClockBridge.random().nextInt(8) + 1);
        });
    }
}
