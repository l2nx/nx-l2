/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class Speech {
    public void say(Npc npc, NpcStringId line, String... parameters) {
        npc.say(ChatType.NPC_GENERAL, line, parameters);
    }

    /** Only a question mark: it has noticed somebody. */
    public void wonder(Npc npc) {
        npc.say(ChatType.NPC_GENERAL, "?");
    }

    public void sayBySummon(Summon summon, NpcStringId line) {
        summon.say(ChatType.NPC_GENERAL, line);
    }

    public void sayWithin(Npc npc, int range, NpcStringId line) {
        npc.sayInRange(range, ChatType.NPC_GENERAL, NpcLine.localized(line));
    }

    /** In the chat channel of players, not in that of NPCs. */
    public void sayInGeneralChat(Npc npc, NpcStringId line) {
        npc.say(ChatType.GENERAL, line);
    }

    /** In the shout channel of players, not in that of NPCs. */
    public void sayInShoutChat(Npc npc, NpcStringId line, String... parameters) {
        npc.say(ChatType.SHOUT, line, parameters);
    }

    public void showToEverybody(NpcStringId line, Duration time) {
        World.broadcastToAllOnlinePlayers(ScreenLineShown.of(line, time));
    }

    public void announce(ServerLineShown line) {
        World.broadcastToAllOnlinePlayers(line);
    }

    public void whisper(Npc npc, Player player, NpcStringId line, String... parameters) {
        npc.sayTo(player, ChatType.WHISPER, line, parameters);
    }

    public void shout(Npc npc, NpcStringId line, String... parameters) {
        npc.say(ChatType.NPC_SHOUT, line, parameters);
    }

    /** Heard in the whole map region of the NPC, however far away. */
    public void shoutInRegion(Npc npc, NpcStringId line, String... parameters) {
        final NpcSpoke shout = NpcSpoke.builder()
                .npcHandle(npc.getObjectId())
                .npcDisplayId(npc.getTemplate().getDisplayId())
                .type(ChatType.NPC_SHOUT)
                .line(NpcLine.localized(line, parameters))
                .build();
        Audience.emit(shout, send -> World.forEachPlayerInMapRegion(npc, player -> send.accept(player.getPort())));
    }
}
