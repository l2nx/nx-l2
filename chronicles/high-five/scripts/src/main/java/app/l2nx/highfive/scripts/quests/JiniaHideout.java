/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.quests;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.Quest;

/**
 * The hideout where Jinia tells four quests, a run for each player. Q10283 brings her to the open world for some minutes too, and
 * whoever has left the hideout early may go on with her there: then there is no run.
 */
public final class JiniaHideout {
    private static final int SIRRA = 32762;

    private JiniaHideout() {}

    /** The talk is over: the player does not come back to this run. */
    public static void leave(Npc jinia, Player player) {
        final InstanceWorld run = InstanceManager.getInstance().getWorld(jinia);
        if (run != null) {
            run.removeAllowed(player);
        }
    }

    /** Once in each run, also in a new one after the player has left the run she came to. In the open world she would stay for good. */
    public static void bringSirra(Npc jinia, NpcStringId words) {
        final InstanceWorld run = InstanceManager.getInstance().getWorld(jinia);
        if ((run != null) && (run.getNpc(SIRRA) == null)) {
            final Npc sirra = Quest.addSpawn(SIRRA, -23905, -8790, -5384, 56238, false, 0, false, run.getInstanceId());
            sirra.say(ChatType.NPC_GENERAL, words);
        }
    }
}
