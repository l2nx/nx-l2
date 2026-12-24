/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.movement;

import app.l2nx.highfive.ai.SummonAI;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;

/**
 * A summon comes after its owner has arrived, as a piece of work of its own: among 2,500 it costs about as much as the
 * owner to show either of them to everybody.
 */
public final class SummonArrival {
    private SummonArrival() {}

    public static void follow(Player owner) {
        final Summon summon = owner.getSummon();
        if (summon == null) {
            return;
        }
        MassWork.runNext(Kind.PLAYER, owner, () -> {
            // Dismissed meanwhile, or its owner is on the way elsewhere and calls it there.
            if (owner.getSummon() == summon && !owner.isTeleporting()) {
                bring(summon, owner);
            }
        });
    }

    private static void bring(Summon summon, Player owner) {
        summon.setFollowStatus(false);
        summon.teleToLocation(owner.getLocation(), false);
        ((SummonAI) summon.getAI()).setStartFollowController(true);
        summon.setFollowStatus(true);
        summon.showSummoned();
    }
}
