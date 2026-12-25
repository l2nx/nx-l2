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
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Ranku;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Ranku strangles his scapegoats while he is attacked; where one falls to a player he brings something worse.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class Ranku implements Script {
    private static final int RANKU = 25542;
    private static final int SCAPEGOAT = 32305;
    private static final int WHAT_COMES_OF_IT = 25543;
    private static final Duration BETWEEN_TWO_GRIPS = Duration.ofSeconds(1);
    private static final int PART_OF_LIFE = 100;
    private static final int SIGHT = 2_000;

    private final Death death;
    private final Movements movements;
    private final Neighbours neighbours;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final ScriptState<Throat> throats = ScriptState.of(Throat.class, Throat::new);

    private static final class Throat {
        private boolean isHeld;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(RANKU).attack(this::strangle);
        on.npc(SCAPEGOAT).kill(this::bringWorse);
    }

    private void strangle(Attack attack) {
        final Npc ranku = attack.npc();
        for (Npc minion : spawns.minionsOf(ranku)) {
            final Throat throat = throats.of(minion);
            if (!minion.isDead() && !throat.isHeld) {
                throat.isHeld = true;
                speech.say(minion, NpcStringId.DON_T_KILL_ME_PLEASE_SOMETHING_S_STRANGLING_ME);
                timers.with(minion, ranku).every(BETWEEN_TWO_GRIPS, () -> tighten(ranku, minion));
            }
        }
    }

    /** Somebody who watches gets the credit. */
    private void tighten(Npc ranku, Npc minion) {
        if (!ranku.isDead() && !minion.isDead()) {
            final List<Player> watchers = new ArrayList<>();
            neighbours.forEach(minion, SIGHT, Player.class, watchers::add);
            final Player one = watchers.isEmpty()
                    ? null
                    : watchers.get(ClockBridge.random().nextInt(watchers.size()));
            death.wound(minion, minion.getMaxHp() / PART_OF_LIFE, one);
        }
    }

    private void bringWorse(Kill kill) {
        final Npc ranku = spawns.leaderOf(kill.npc());
        if ((ranku != null) && !ranku.isDead()) {
            movements.teleport(
                    spawns.spawnMinion(ranku, WHAT_COMES_OF_IT), kill.npc().getLocation());
        }
    }
}
