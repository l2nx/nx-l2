/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.block.BlockLists;
import app.l2nx.highfive.chat.ChatChannel.Factions;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.faction.FactionSides;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.model.Faction;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ChatChannelsTest {
    private static final String LINE = "Hello there";
    private static final int SPEAKER = 268_435_456;

    private final Player speaker = player("Alice");
    private final Player friend = player("Bob");
    private final Player ignoring = player("Carol");
    private final Player opponent = player("Dave");
    private boolean factionSystem;
    private boolean factionChat;

    @BeforeEach
    void takeSides() {
        factionSystem = FactionSystemConfig.FACTION_SYSTEM_ENABLED;
        factionChat = FactionSystemConfig.FACTION_SPECIFIC_CHAT;
        FactionSystemConfig.FACTION_SYSTEM_ENABLED = true;
        FactionSystemConfig.FACTION_SPECIFIC_CHAT = true;
        when(speaker.getObjectId()).thenReturn(SPEAKER);
        for (Player good : List.of(speaker, friend, ignoring)) {
            WorldLoopExtension.runInPass(() -> FactionSides.join(good, Faction.GOOD));
        }
        WorldLoopExtension.runInPass(() -> FactionSides.join(opponent, Faction.EVIL));
        WorldLoopExtension.runInPass(() -> BlockLists.restore(ignoring, List.of(SPEAKER)));
    }

    @AfterEach
    void restore() {
        FactionSystemConfig.FACTION_SYSTEM_ENABLED = factionSystem;
        FactionSystemConfig.FACTION_SPECIFIC_CHAT = factionChat;
    }

    @ParameterizedTest(name = "{0}: an opponent hears it {1}")
    @CsvSource({"ANY, true", "OWN, false"})
    void say_shouldKeepTheLineFromWhoIgnoresTheSpeakerAndFromOtherFactions(Factions factions, boolean opponentHears) {
        say(channel(factions).build());

        assertThat(heardBy(speaker)).containsExactly(LINE);
        assertThat(heardBy(friend)).containsExactly(LINE);
        assertThat(heardBy(ignoring)).isEmpty();
        assertThat(heardBy(opponent)).hasSize(opponentHears ? 1 : 0);
    }

    @Test
    void say_shouldScrambleTheTextForOpponentsOnly() {
        say(channel(Factions.SCRAMBLED).build());

        assertThat(heardBy(friend)).containsExactly(LINE);
        assertThat(heardBy(opponent))
                .singleElement()
                .asString()
                .hasSameSizeAs(LINE)
                .isNotEqualTo(LINE);
    }

    @Test
    void say_shouldReachWhoIgnoresTheSpeaker_whenTheTalkWasAskedFor() {
        say(channel(Factions.ANY).heardByWhoIgnores(true).build());

        assertThat(heardBy(ignoring)).containsExactly(LINE);
    }

    @Test
    void say_shouldTellTheSpeakerOnly_whenTheChannelRefuses() {
        final List<ChatMessage> archive = new ArrayList<>();

        say(channel(Factions.ANY)
                .refusal(_ -> ChatRefusal.of(ServerText.NOT_IN_PARTY))
                .archive((_, message) -> archive.add(message))
                .build());

        verify(speaker).tell(ServerTextShown.of(ServerText.NOT_IN_PARTY));
        assertThat(heardBy(friend)).isEmpty();
        assertThat(archive).isEmpty();
    }

    @Test
    void say_shouldArchiveTheLineOnce() {
        final List<ChatMessage> archive = new ArrayList<>();

        say(channel(Factions.ANY).archive((_, message) -> archive.add(message)).build());

        assertThat(archive).extracting(ChatMessage::text).containsExactly(LINE);
    }

    @Test
    void say_shouldDropTheLine_whenThereIsNoSuchChannel() {
        final ChatChannels channels =
                new ChatChannels(List.of(channel(Factions.ANY).build()), new ChatService(new Snooping()));

        WorldLoopExtension.runInPass(() -> channels.say(speaker, ChatType.CLAN, LINE));

        assertThat(heardBy(speaker)).isEmpty();
        assertThat(heardBy(friend)).isEmpty();
    }

    @Test
    void constructor_shouldFail_whenTwoChannelsClaimOneType() {
        final List<ChatChannel> two =
                List.of(channel(Factions.ANY).build(), channel(Factions.OWN).build());

        assertThatThrownBy(() -> new ChatChannels(two, new ChatService(new Snooping())))
                .isInstanceOf(IllegalStateException.class);
    }

    private ChatChannel.ChatChannelBuilder channel(Factions factions) {
        return ChatChannel.builder()
                .type(ChatType.PARTY)
                .refusal(_ -> null)
                .audience(_ -> List.of(speaker, friend, ignoring, opponent))
                .factions(factions);
    }

    private void say(ChatChannel channel) {
        final ChatChannels channels = new ChatChannels(List.of(channel), new ChatService(new Snooping()));
        WorldLoopExtension.runInPass(() -> channels.say(speaker, channel.type(), LINE));
    }

    private static List<String> heardBy(Player player) {
        final ArgumentCaptor<ChatMessage> heard = ArgumentCaptor.forClass(ChatMessage.class);
        verify(player.getPort(), atLeast(0)).emit(heard.capture());
        return heard.getAllValues().stream().map(ChatMessage::text).toList();
    }

    private static Player player(String name) {
        final Player player = mock(Player.class);
        when(player.getName()).thenReturn(name);
        final ClientPort port = mock(ClientPort.class);
        doCallRealMethod().when(port).emitShared(any());
        when(player.getPort()).thenReturn(port);
        return player;
    }
}
