/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.model.LastTalk;

/**
 * Which NPC a player last turned to, for packets that name none: the lists of a warehouse, a trainer or the manor. Every
 * reader checks the distance itself, the player may have walked away.
 */
public final class Talks {
    private Talks() {}

    public static void turnTo(Player player, Npc npc) {
        LastTalk.KEY.attach(
                player,
                LastTalk.builder()
                        .npcHandle(npc.getObjectId())
                        .npcId(npc.getId())
                        .build());
    }

    /** @return {@code null} when the player turned to none yet, or it left the world */
    public static Npc npcOf(Player player) {
        final LastTalk last = LastTalk.KEY.get(player);
        return (last != null)
                        && (World.findObject(last.npcHandle()) instanceof Npc npc)
                        && (npc.getId() == last.npcId())
                ? npc
                : null;
    }
}
