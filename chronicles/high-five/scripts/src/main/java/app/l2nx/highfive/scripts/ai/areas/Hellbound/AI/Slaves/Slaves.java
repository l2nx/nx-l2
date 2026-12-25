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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Slaves;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/**
 * Whoever kills a watchman or a summoner frees the natives they lead, and has the trust of the island for it.
 *
 * @author DS
 */
@RequiredArgsConstructor
public final class Slaves implements Script {
    private static final int[] MASTERS = {22320, 22321};
    private static final int LAST_LEVEL_WITH_SLAVES = 4;
    private static final int LAST_LEVEL_OF_TRUST = 2;
    private static final int TRUST_FOR_A_SLAVE = 10;
    private static final Duration UNTIL_THEY_SEE_IT = Duration.ofSeconds(1);
    private static final Location FREEDOM = new Location(-25451, 252291, -3252, 3500);

    private final Death death;
    private final Hellbound hellbound;
    private final Movements movements;
    private final NpcAi ai;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(MASTERS).spawn(this::comeWithSlaves).kill(this::free);
    }

    private void comeWithSlaves(Npc master) {
        death.tellOfTheKillAfter(master, UNTIL_THEY_SEE_IT);
        if (hellbound.level() > LAST_LEVEL_WITH_SLAVES) {
            spawns.dismissMinions(master);
        }
    }

    private void free(Kill kill) {
        for (Npc slave : spawns.minionsOf(kill.npc())) {
            if (!slave.isDead()) {
                ai.forgetHate(slave);
                ai.breakOff(slave);
                speech.say(slave, NpcStringId.THANK_YOU_FOR_SAVING_ME_FROM_THE_CLUTCHES_OF_EVIL);
                if ((hellbound.level() >= 1) && (hellbound.level() <= LAST_LEVEL_OF_TRUST)) {
                    hellbound.addTrustUnrated(TRUST_FOR_A_SLAVE);
                }
                movements.moveTo(slave, FREEDOM);
                timers.with(slave)
                        .after(
                                Duration.ofSeconds(slave.getTemplate().getCorpseTime()),
                                () -> spawns.despawn(slave));
            }
        }
    }
}
