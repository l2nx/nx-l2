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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.ZealotOfShilen;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * The guards of the air harbour fight the Zealots of Shilen for ever.
 *
 * @author nonom, Mobius
 */
@RequiredArgsConstructor
public final class ZealotOfShilen implements Script {
    private static final int ZEALOT = 18782;
    private static final int[] GUARDS = {32628, 32629};
    private static final String IN_A_FIGHT = "32628-01.html";
    private static final Duration BETWEEN_TWO_LOOKS_AROUND = Duration.ofSeconds(10);

    private final Timers timers;
    private final NpcAi ai;
    private final Death death;
    private final Neighbours neighbours;

    @Override
    public void register(ScriptRegistration on) {
        List.of("32628.html", "32629.html", IN_A_FIGHT).forEach(on::requirePage);
        on.npc(ZEALOT).spawn(zealot -> ai.letWander(zealot, false));
        on.npc(GUARDS)
                .spawn(this::takePost)
                .firstTalk(talk -> talk.open(
                        talk.npc().isAttackingNow() ? IN_A_FIGHT : talk.npc().getId() + ".html"));
    }

    private void takePost(Npc guard) {
        death.prevent(guard);
        ai.neverReturn(guard);
        timers.with(guard).every(BETWEEN_TWO_LOOKS_AROUND, () -> lookAround(guard));
    }

    private void lookAround(Npc guard) {
        if (guard.isAttackingNow() || guard.isDead()) {
            return;
        }
        final Monster nearest =
                neighbours.nearest(guard, Monster.class, monster -> !monster.isDead() && !monster.isDecayed());
        if (nearest != null) {
            ai.attack(guard, nearest);
        }
    }
}
