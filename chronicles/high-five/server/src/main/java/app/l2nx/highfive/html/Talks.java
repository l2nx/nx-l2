/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.NpcRef;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;

/**
 * Which NPC a player last turned to, for packets that name none: the lists of a warehouse, a trainer or the manor. Every
 * reader checks the distance itself, the player may have walked away.
 */
public final class Talks {
    private static final ComponentKey<LastTalk> LAST_TALK = ComponentKey.of(LastTalk.class);

    private Talks() {}

    public static void turnTo(Player player, Npc npc) {
        LAST_TALK.attach(player, new LastTalk(NpcRef.of(npc)));
    }

    /** @return {@code null} when the player turned to none yet, or it left the world */
    public static Npc npcOf(Player player) {
        final LastTalk last = LAST_TALK.get(player);
        return last == null ? null : last.npc().find();
    }

    /** The NPC a player last turned to. */
    private record LastTalk(NpcRef npc) {}
}
