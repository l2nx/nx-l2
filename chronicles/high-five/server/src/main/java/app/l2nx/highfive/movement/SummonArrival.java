/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
