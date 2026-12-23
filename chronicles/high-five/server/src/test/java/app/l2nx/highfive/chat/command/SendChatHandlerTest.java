/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.character.CharacterService;
import app.l2nx.highfive.character.view.WorldLeft;
import app.l2nx.highfive.chat.ChatChannels;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.Whispers;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.handler.IVoicedCommandHandler;
import app.l2nx.highfive.handler.VoicedCommandHandler;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.FloodProtectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
class SendChatHandlerTest {
    private final Player player = mock(Player.class);
    private final ClientPort port = mock(ClientPort.class);
    private final ChatChannels channels = mock(ChatChannels.class);
    private final Whispers whispers = mock(Whispers.class);
    private final FloodProtectors floodProtectors = mock(FloodProtectors.class);
    private final SendChatHandler handler = new SendChatHandler(channels, whispers);

    private final boolean jailDisablesChat = GeneralConfig.JAIL_DISABLE_CHAT;

    @BeforeEach
    void connect() {
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(player.getClient()).thenReturn(client);
        when(floodProtectors.admits(any())).thenReturn(true);
    }

    @AfterEach
    void restore() {
        GeneralConfig.JAIL_DISABLE_CHAT = jailDisablesChat;
    }

    @BeforeEach
    void setUp() {
        when(player.getPort()).thenReturn(port);
    }

    @Nested
    class Context {
        @Test
        void context_shouldBeThePlayerInTheWorld() {
            assertThat(handler.context()).isSameAs(GameContexts.WORLD);
        }
    }

    @Nested
    class Handle {
        @Test
        void handle_shouldShowTheSpamMessage_whenAPlayerSendsMoreThan105Characters() {
            handler.handle(
                    player,
                    SendChat.builder()
                            .text("a".repeat(106))
                            .type(ChatType.GENERAL)
                            .build());

            verify(port).emit(MessageShown.of(MessageKey.CHAT_INPUT_SPAM_BAN));
        }

        @ParameterizedTest(name = "{0} characters, spam answered: {1}")
        @CsvSource({"2048,false", "2049,true"})
        void handle_shouldShowTheSpamMessageOnlyPastTheGmCap_whenAGmSpeaks(int length, boolean spam) {
            when(player.isGM()).thenReturn(true);

            WorldLoopExtension.runInPass(() -> handler.handle(
                    player,
                    SendChat.builder()
                            .text("a".repeat(length))
                            .type(ChatType.GENERAL)
                            .build()));

            verify(port, spam ? times(1) : never()).emit(MessageShown.of(MessageKey.CHAT_INPUT_SPAM_BAN));
        }

        @Test
        void handle_shouldAnswerAsToANameNobodyHas_whenTheWhisperTargetIsLongerThanAnyName() {
            handler.handle(player, whisper("a".repeat(CharacterService.MAX_NAME_LENGTH + 1)));

            verify(port).emit(MessageShown.of(MessageKey.PLAYER_NOT_ONLINE));
            verifyNoInteractions(whispers, channels);
        }

        @Test
        void handle_shouldPassAWhisperOn_whenTheTargetHasTheLongestNameLength() {
            final String target = "a".repeat(CharacterService.MAX_NAME_LENGTH);

            WorldLoopExtension.runInPass(() -> handler.handle(player, whisper(target)));

            verify(whispers).say(player, target, "hi");
            verifyNoInteractions(channels);
        }

        @ParameterizedTest(name = "{0} from jail, a game master {1}: said {2}")
        @CsvSource({"GENERAL, false, true", "PARTY, false, false", "BATTLEFIELD, false, false", "SHOUT, true, true"})
        void handle_shouldCloseEveryChannelButGeneral_toWhoSitsInJail(ChatType type, boolean gameMaster, boolean said) {
            GeneralConfig.JAIL_DISABLE_CHAT = true;
            when(player.isJailed()).thenReturn(true);
            when(player.isGM()).thenReturn(gameMaster);

            WorldLoopExtension.runInPass(() -> handler.handle(player, line(type, "hi")));

            verify(channels, times(said ? 1 : 0)).say(player, type, "hi");
        }

        @ParameterizedTest(name = "{0} too often: said {1}")
        @CsvSource({"PARTY, 0", "CLAN, 0", "BATTLEFIELD, 0", "GENERAL, 1"})
        void handle_shouldRefuseALineToAGroup_whenThePlayerTalksTooFast(ChatType type, int said) {
            when(floodProtectors.admits(any())).thenReturn(false);

            WorldLoopExtension.runInPass(() -> handler.handle(player, line(type, "hi")));

            verify(channels, times(said)).say(player, type, "hi");
        }

        @ParameterizedTest(name = "\"{1}\" on {0}")
        @CsvSource({"PARTY, hi", "PARTY, .hi", "GENERAL, .no_such_command"})
        void handle_shouldRefuseEveryLineAndSaySo_whenThePlayerIsChatBanned(ChatType type, String text) {
            when(player.isChatBanned()).thenReturn(true);
            when(player.getEffectList()).thenReturn(mock(EffectList.class));

            WorldLoopExtension.runInPass(() -> handler.handle(player, line(type, text)));

            verify(port).emit(MessageShown.of(MessageKey.CHAT_PROHIBITED));
            verifyNoInteractions(channels);
        }

        @ParameterizedTest(name = "answering {0}, the client says {1}: {2}")
        @CsvSource({"true, PETITION_PLAYER, PETITION_GM", "false, PETITION_GM, PETITION_PLAYER"})
        void handle_shouldTakeTheSideOfAPetitionFromTheConsultation(boolean answering, ChatType sent, ChatType said) {
            final PetitionManager petitions = mock(PetitionManager.class);
            when(petitions.isAnswering(player)).thenReturn(answering);

            try (MockedStatic<PetitionManager> managers = mockStatic(PetitionManager.class)) {
                managers.when(PetitionManager::getInstance).thenReturn(petitions);
                WorldLoopExtension.runInPass(() -> handler.handle(player, line(sent, "hi")));
            }

            verify(channels).say(player, said, "hi");
        }

        @Test
        void handle_shouldRunADotCommandWithItsTextAsTyped_evenWhenThePlayerIsChatBanned() {
            when(player.isChatBanned()).thenReturn(true);
            final IVoicedCommandHandler changePassword = mock(IVoicedCommandHandler.class);
            final VoicedCommandHandler commands = mock(VoicedCommandHandler.class);
            when(commands.getHandler("changepassword")).thenReturn(changePassword);

            try (MockedStatic<VoicedCommandHandler> registry = mockStatic(VoicedCommandHandler.class)) {
                registry.when(VoicedCommandHandler::getInstance).thenReturn(commands);
                WorldLoopExtension.runInPass(
                        () -> handler.handle(player, line(ChatType.GENERAL, ".changepassword old  new")));
            }

            verify(changePassword).onCommand("changepassword", player, "old  new");
            verifyNoInteractions(channels);
        }

        @Test
        void handle_shouldAllow500Characters_whenTheTextLinksAnItem() {
            // A link without "ID=" stops in the item publishing, after the length check passed and before any channel.
            handler.handle(
                    player,
                    SendChat.builder()
                            .text("\b" + "a".repeat(400))
                            .type(ChatType.GENERAL)
                            .build());

            verify(port, never()).emit(MessageShown.of(MessageKey.CHAT_INPUT_SPAM_BAN));
        }

        @ParameterizedTest(name = "link \"{0}\"")
        @ValueSource(strings = {"ID=", "ID=123", "ID=99999999999", "ID=x"})
        void handle_shouldRefuseTheLine_whenAnItemLinkHasNoValidObjectId(String text) {
            when(player.getInventory()).thenReturn(mock(PlayerInventory.class));

            // The bag belongs to the world loop.
            assertThatCode(() -> WorldLoopExtension.runInPass(() -> handler.handle(
                            player,
                            SendChat.builder().text(text).type(ChatType.GENERAL).build())))
                    .doesNotThrowAnyException();
            verifyNoInteractions(channels);
        }

        @ParameterizedTest(name = "text \"{0}\" on channel {1}")
        @CsvSource({"x,", "'',GENERAL"})
        void handle_shouldCancelAndLeaveTheWorld_whenThePacketIsForged(String text, ChatType type) {
            final Disconnection disconnection = mock(Disconnection.class);
            try (MockedStatic<Disconnection> disconnections = mockStatic(Disconnection.class)) {
                disconnections.when(() -> Disconnection.of(player)).thenReturn(disconnection);

                handler.handle(player, SendChat.builder().text(text).type(type).build());
            }

            verify(port).emit(ActionCancelled.INSTANCE);
            verify(disconnection).dropWith(WorldLeft.INSTANCE);
        }
    }

    private static SendChat whisper(String target) {
        return SendChat.builder()
                .text("hi")
                .type(ChatType.WHISPER)
                .target(target)
                .build();
    }

    private static SendChat line(ChatType type, String text) {
        return SendChat.builder().text(text).type(type).build();
    }
}
