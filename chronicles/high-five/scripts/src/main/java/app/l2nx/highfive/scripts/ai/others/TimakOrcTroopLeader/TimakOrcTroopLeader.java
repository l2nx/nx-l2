/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.ai.others.TimakOrcTroopLeader;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.holders.npc.MinionHolder;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * A troop leader of the Timak orcs calls its troop one after the other while it is struck.
 *
 * @author Mobius
 */
@RequiredArgsConstructor
public final class TimakOrcTroopLeader implements Script {
    private static final int TIMAK_ORC_TROOP_LEADER = 20767;
    private static final int LARGEST_TROOP = 3;
    private static final List<NpcStringId> CALLS = List.of(
            NpcStringId.COME_OUT_YOU_CHILDREN_OF_DARKNESS,
            NpcStringId.SHOW_YOURSELVES,
            NpcStringId.DESTROY_THE_ENEMY_MY_BROTHERS,
            NpcStringId.FORCES_OF_DARKNESS_FOLLOW_ME);

    private final Spawns spawns;
    private final Speech speech;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(TIMAK_ORC_TROOP_LEADER).attack(attack -> callOne(attack.npc()));
    }

    private void callOne(Npc leader) {
        final StatSet parameters = leader.getTemplate().getParameters();
        if (leader.isDead()
                || leader.isTeleporting()
                || (ClockBridge.random().nextInt(1, 101) > parameters.getInt("SummonPrivateRate", 0))) {
            return;
        }
        final List<Integer> troop =
                spawns.minionsOf(leader).stream().map(Npc::getId).toList();
        if (troop.size() >= LARGEST_TROOP) {
            return;
        }
        parameters.getMinionList("Privates").stream()
                .map(MinionHolder::getId)
                .filter(orc -> !troop.contains(orc))
                .findFirst()
                .ifPresent(orc -> {
                    speech.say(leader, CALLS.get(ClockBridge.random().nextInt(CALLS.size())));
                    spawns.spawnMinion(leader, orc);
                });
    }
}
