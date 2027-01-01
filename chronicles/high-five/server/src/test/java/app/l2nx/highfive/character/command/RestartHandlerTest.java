/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.character.CharacterService;
import app.l2nx.highfive.character.view.RestartAnswered;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.sevensigns.SevenSignsFestival;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.trade.PrivateStores;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@ResourceLock(ClockBridgeExtension.LOCK)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RestartHandlerTest {
    private final CharacterService characters = mock(CharacterService.class);
    private final RestartHandler handler = new RestartHandler(characters);
    private final GameClient client = mock(GameClient.class);
    private final Player player = mock(Player.class);
    private final ClientPort playerPort = mock(ClientPort.class);
    private final ClientPort clientPort = mock(ClientPort.class);
    private final AttackStanceTaskManager stances = mock(AttackStanceTaskManager.class);
    private final ClientView view = mock(ClientView.class);
    /** What waits until nobody has the player among its viewers any more. */
    private final List<Runnable> whenLeft = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(player.clientView()).thenReturn(view);
        doAnswer(call -> whenLeft.add(call.getArgument(0))).when(view).whenLeft(any());
        when(player.getClient()).thenReturn(client);
        when(player.getPort()).thenReturn(playerPort);
        when(client.port()).thenReturn(clientPort);
        when(player.hasEnteredWorld()).thenReturn(true);
    }

    @Nested
    class Context {
        @Test
        void context_shouldBeACharacterInTheWorldOrOnItsWay() {
            assertThat(handler.context()).isSameAs(GameContexts.CHARACTER);
        }
    }

    @Nested
    class Handle {
        @Test
        void handle_shouldRefuse_whenTheCharacterIsStillEntering() {
            when(player.hasEnteredWorld()).thenReturn(false);

            // At once, whatever waits: the entry asked for right behind it would overtake the request.
            try (BusyMassWork _ = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> handler.handle(player, Restart.INSTANCE));

                verify(playerPort).emit(RestartAnswered.REFUSED);
            }
            verifyNoInteractions(characters);
        }

        @Test
        void handle_shouldRefuseWithAMessage_whenThePlayerIsInCombat() {
            when(stances.hasAttackStanceTask(player)).thenReturn(true);

            try (MockedStatic<AttackStanceTaskManager> stance = mockStatic(AttackStanceTaskManager.class)) {
                stance.when(AttackStanceTaskManager::getInstance).thenReturn(stances);

                WorldLoopExtension.runInPass(() -> handler.handle(player, Restart.INSTANCE));
            }

            final InOrder order = inOrder(playerPort);
            order.verify(playerPort).emit(MessageShown.of(MessageKey.CANNOT_RESTART_IN_COMBAT));
            order.verify(playerPort).emit(RestartAnswered.REFUSED);
            order.verify(playerPort).emit(ActionCancelled.INSTANCE);
            verifyNoInteractions(characters);
        }

        @Test
        void handle_shouldRefuseWithoutCancellingTheAction_whenThePlayerTrades() {
            WorldLoopExtension.runInPass(() -> {
                PrivateStores.open(player, PrivateStoreType.SELL);
                handler.handle(player, Restart.INSTANCE);
            });

            verify(playerPort).emit(RestartAnswered.REFUSED);
            verify(playerPort, never()).emit(ActionCancelled.INSTANCE);
            verifyNoInteractions(characters);
        }

        @Test
        void handle_shouldAnswerAndShowTheList_whenThePlayerMayLeave() {
            when(player.canLogout()).thenReturn(true);
            final Disconnection disconnection = mock(Disconnection.class);

            try (MockedStatic<AttackStanceTaskManager> stance = mockStatic(AttackStanceTaskManager.class);
                    MockedStatic<Disconnection> disconnections = mockStatic(Disconnection.class)) {
                stance.when(AttackStanceTaskManager::getInstance).thenReturn(stances);
                disconnections.when(() -> Disconnection.of(client, player)).thenReturn(disconnection);

                WorldLoopExtension.runInPass(() -> handler.handle(player, Restart.INSTANCE));
            }
            // The others still tell this client what they do: nothing of the world belongs into the list of characters.
            verifyNoInteractions(clientPort);
            verify(characters, never()).showCharacterList(client);
            whenLeft.forEach(Runnable::run);

            final InOrder order = inOrder(disconnection, clientPort, characters);
            order.verify(characters).endActivities(player);
            order.verify(characters).enteredOfflineMode(player);
            order.verify(disconnection).storeAndDelete();
            order.verify(clientPort).emit(RestartAnswered.ACCEPTED);
            order.verify(characters).showCharacterList(client);
            verify(playerPort, never()).emit(any());
        }

        @Test
        void handle_shouldAnswer_whenAWindowOfAnEnchantIsOpen() {
            when(player.canLogout()).thenReturn(true);

            try (MockedStatic<AttackStanceTaskManager> stance = mockStatic(AttackStanceTaskManager.class);
                    MockedStatic<Disconnection> disconnections = mockStatic(Disconnection.class)) {
                stance.when(AttackStanceTaskManager::getInstance).thenReturn(stances);
                disconnections.when(() -> Disconnection.of(client, player)).thenReturn(mock(Disconnection.class));

                WorldLoopExtension.runInPass(() -> {
                    EnchantWindows.openWithScroll(player, mock(Item.class));
                    EnchantWindows.openWithStone(player, mock(Item.class));
                    handler.handle(player, Restart.INSTANCE);
                });
            }
            whenLeft.forEach(Runnable::run);

            verify(clientPort).emit(RestartAnswered.ACCEPTED);
        }

        @Test
        void handle_shouldStopAfterTheOfflineHandOver_whenThePlayerEntersOfflineMode() {
            when(player.canLogout()).thenReturn(true);
            when(characters.enteredOfflineMode(player)).thenReturn(true);

            try (MockedStatic<AttackStanceTaskManager> stance = mockStatic(AttackStanceTaskManager.class)) {
                stance.when(AttackStanceTaskManager::getInstance).thenReturn(stances);

                WorldLoopExtension.runInPass(() -> handler.handle(player, Restart.INSTANCE));
            }

            verifyNoInteractions(clientPort);
            verify(characters, never()).showCharacterList(client);
        }
    }

    /** Of a player whose party is registered for the Festival of Darkness. */
    @Nested
    class Festival {
        private final Party party = mock(Party.class);
        private final SevenSignsFestival festival = mock(SevenSignsFestival.class);

        @BeforeEach
        void register() {
            when(player.getName()).thenReturn("Alice");
            when(player.isFestivalParticipant()).thenReturn(true);
            when(player.canLogout()).thenCallRealMethod();
            when(player.isInParty()).thenCallRealMethod();
            when(player.getParty()).thenCallRealMethod();
            setField(player, "party", party);
        }

        private void restart() {
            try (MockedStatic<AttackStanceTaskManager> stance = mockStatic(AttackStanceTaskManager.class);
                    MockedStatic<SevenSignsFestival> festivals = mockStatic(SevenSignsFestival.class);
                    MockedStatic<Disconnection> disconnections = mockStatic(Disconnection.class)) {
                stance.when(AttackStanceTaskManager::getInstance).thenReturn(stances);
                festivals.when(SevenSignsFestival::getInstance).thenReturn(festival);
                disconnections.when(() -> Disconnection.of(client, player)).thenReturn(mock(Disconnection.class));

                WorldLoopExtension.runInPass(() -> handler.handle(player, Restart.INSTANCE));
            }
        }

        @Test
        void handle_shouldTellThePartyOnce_whenTheFestivalHasNotBegun() {
            restart();

            verify(party)
                    .tell(ServerTextShown.builder(ServerText.REMOVED_FROM_UPCOMING_FESTIVAL)
                            .player("Alice")
                            .build());
            verifyNoMoreInteractions(party);
        }

        @Test
        void handle_shouldTellThePartyNothing_whenThePlayerHasToStay() {
            WorldLoopExtension.runInPass(() -> EventPlayers.register(player));

            restart();

            verify(playerPort).emit(RestartAnswered.REFUSED);
            verifyNoInteractions(party);
        }

        @Test
        void handle_shouldRefuse_whileTheFestivalRuns() {
            when(festival.isFestivalInitialized()).thenReturn(true);

            restart();

            verify(player).tell(ServerText.CANNOT_RESTART_IN_FESTIVAL);
            verify(playerPort).emit(RestartAnswered.REFUSED);
            verifyNoInteractions(party);
        }
    }
}
