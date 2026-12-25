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
package app.l2nx.highfive.scripts.ai.others.FleeMonsters;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * Rabbits, elpies and victims run away from whoever strikes them.
 *
 * @author Mobius, NosBit
 */
@RequiredArgsConstructor
public final class FleeMonsters implements Script {
    private static final int[] VICTIMS = {18150, 18151, 18152, 18153, 18154, 18155, 18156, 18157};
    private static final int RABBIT = 20002;
    private static final int[] ELPIES = {20432, 22228, 25604};
    private static final int DISTANCE = 500;

    private final NpcAi ai;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(VICTIMS).attack(this::flee).moveFinished(this::calmDown);
        on.npc(RABBIT).attack(this::flee).moveFinished(this::calmDown);
        on.npc(ELPIES).attack(this::flee).moveFinished(this::calmDown);
    }

    private void flee(Attack attack) {
        ai.pause(attack.npc());
        movements.fleeFrom(attack.npc(), new Location(attack.attacker()), DISTANCE);
    }

    /** It goes home by itself, and does not turn against whoever has struck it. */
    private void calmDown(Npc fled) {
        if (fled.isCoreAIDisabled()) {
            ai.forgetHate(fled);
            ai.resume(fled);
        }
    }
}
