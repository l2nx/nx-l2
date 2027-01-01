/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SpeechTest {
    private static final NpcStringId LINE =
            NpcStringId.THE_DEFENDERS_OF_S1_CASTLE_WILL_BE_TELEPORTED_TO_THE_INNER_CASTLE;

    private final MapRegionData regions = mock(MapRegionData.class);

    @Test
    void shoutInRegion_shouldSendOneEventToThePlayersInTheMapRegionOfTheNpcOnly() {
        final NpcTemplate template = mock(NpcTemplate.class);
        when(template.getDisplayId()).thenReturn(35095);
        final Npc npc = mock(Npc.class);
        when(npc.getObjectId()).thenReturn(7);
        when(npc.getTemplate()).thenReturn(template);
        when(regions.getMapRegionLocId(npc)).thenReturn(912);
        final RecordingPort first = new RecordingPort();
        final RecordingPort distant = new RecordingPort();
        final RecordingPort second = new RecordingPort();
        final List<Player> players = List.of(player(first, 912), player(distant, 913), player(second, 912));

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<World> world = mockStatic(World.class, CALLS_REAL_METHODS);
                    MockedStatic<MapRegionData> data = mockStatic(MapRegionData.class)) {
                data.when(MapRegionData::getInstance).thenReturn(regions);
                world.when(World::getPlayers).thenReturn(players);

                new Speech().shoutInRegion(npc, LINE, "Gludio");
            }
        });

        assertThat(first.events())
                .containsExactly(NpcSpoke.builder()
                        .npcHandle(7)
                        .npcDisplayId(35095)
                        .type(ChatType.NPC_SHOUT)
                        .line(NpcLine.localized(LINE, "Gludio"))
                        .build());
        assertThat(second.events()).hasSize(1).first().isSameAs(first.events().getFirst());
        assertThat(distant.events()).isEmpty();
    }

    @Test
    void sayInShoutChat_shouldFillInWhatIsGiven() {
        final Npc npc = mock(Npc.class);

        new Speech().sayInShoutChat(npc, LINE, "Gludio");
        new Speech().sayInShoutChat(npc, LINE);

        verify(npc).say(ChatType.SHOUT, LINE, "Gludio");
        verify(npc).say(ChatType.SHOUT, LINE);
    }

    @Test
    void wonder_shouldSayAQuestionMark_inTheChatOfNpcs() {
        final Npc npc = mock(Npc.class);

        new Speech().wonder(npc);

        verify(npc).say(ChatType.NPC_GENERAL, "?");
    }

    private Player player(RecordingPort port, int region) {
        final Player player = mock(Player.class);
        when(player.getPort()).thenReturn(port);
        when(regions.getMapRegionLocId(player)).thenReturn(region);
        return player;
    }
}
