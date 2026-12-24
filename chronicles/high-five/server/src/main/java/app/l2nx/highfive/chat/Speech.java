/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import org.springframework.stereotype.Component;

/** What NPCs say. */
@Component
public class Speech {
    public void say(Npc npc, NpcStringId line, String... parameters) {
        npc.say(ChatType.NPC_GENERAL, line, parameters);
    }

    /** In the chat channel of players, not in that of NPCs. */
    public void sayInGeneralChat(Npc npc, NpcStringId line) {
        npc.say(ChatType.GENERAL, line);
    }

    /** Only this player hears it. */
    public void whisper(Npc npc, Player player, NpcStringId line) {
        npc.sayTo(player, ChatType.WHISPER, line);
    }

    /** Heard from farther away. */
    public void shout(Npc npc, NpcStringId line) {
        npc.say(ChatType.NPC_SHOUT, line);
    }
}
