/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import app.l2nx.highfive.entity.actor.Npc;
import org.springframework.stereotype.Component;

/** What NPCs say to everybody who sees them. */
@Component
public class Speech {
    public void say(Npc npc, NpcStringId line) {
        npc.say(ChatType.NPC_GENERAL, line);
    }

    /** Heard from farther away. */
    public void shout(Npc npc, NpcStringId line) {
        npc.say(ChatType.NPC_SHOUT, line);
    }
}
