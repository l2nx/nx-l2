/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.exchange.ExchangeRefusals;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.exchange.view.ExchangeAsked;
import app.l2nx.highfive.exchange.view.ExchangeClosed;
import app.l2nx.highfive.friend.FriendInvitation;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.RequestingPlayers;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ExchangeRequestTest {
    private static final int LEVEL = 85;
    private static final MessageShown REFUSAL = MessageShown.of(
            MessageKey.WHILE_OPERATING_A_PRIVATE_STORE_OR_WORKSHOP_YOU_CANNOT_DISCARD_DESTROY_OR_TRADE_AN_ITEM);

    private final List<ViewEvent> shownToAsking = new ArrayList<>();
    private final List<ViewEvent> shownToAsked = new ArrayList<>();
    private final RequestingPlayers players = new RequestingPlayers();
    private final Player asking = player("Asking", shownToAsking);
    private final Player asked = player("Asked", shownToAsked);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final MockedStatic<ExchangeRefusals> refusals = mockStatic(ExchangeRefusals.class);
    private final MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class);

    private Player player(String name, List<ViewEvent> shown) {
        final Player player = players.enter(name);
        doAnswer(call -> shown.add(call.getArgument(0))).when(player).tell(any(ViewEvent.class));
        doAnswer(call -> shown.add(MessageShown.of(call.getArgument(0))))
                .when(player)
                .tell(any(MessageKey.class));
        doAnswer(call -> shown.add(ServerTextShown.of(call.<ServerText>getArgument(0))))
                .when(player)
                .tell(any(ServerText.class));
        when(player.getLevel()).thenReturn(LEVEL);
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn(name);
        when(player.getAppearance()).thenReturn(appearance);
        return player;
    }

    @BeforeEach
    void nothingStandsAgainstIt() {
        final GameClient client = mock(GameClient.class);
        when(asking.getClient()).thenReturn(client);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(PacketLimit.QUESTION)).thenReturn(true);
        refusals.when(() -> ExchangeRefusals.about(any(), any())).thenCallRealMethod();
    }

    @AfterEach
    void close() {
        List.of(refusals, exchanges).forEach(MockedStatic::close);
        players.close();
    }

    private static MessageShown about(MessageKey message, String name) {
        return MessageShown.of(message, new MessageParam.PlayerName(name));
    }

    private boolean isAsked() {
        return WorldLoopExtension.callInPass(() -> PlayerRequests.isOpen(asked));
    }

    private void ask(int handle) {
        WorldLoopExtension.runInPass(() -> new AskForExchangeHandler().handle(asking, new AskForExchange(handle)));
    }

    private void answer(boolean accepted) {
        WorldLoopExtension.runInPass(() -> new AnswerExchangeHandler().handle(asked, new AnswerExchange(accepted)));
    }

    @Nested
    class Ask {
        private void ask() {
            ExchangeRequestTest.this.ask(asked.getObjectId());
        }

        private void assertRefusedWith(ViewEvent reason) {
            assertThat(shownToAsking).containsExactly(reason, ActionCancelled.INSTANCE);
            assertThat(shownToAsked).isEmpty();
            assertThat(isAsked()).isFalse();
        }

        @Test
        void context_shouldBeThePlayerInTheWorld() {
            assertThat(new AskForExchangeHandler().context()).isSameAs(GameContexts.WORLD);
        }

        @Test
        void ask_shouldOpenTheQuestionForTheOther() {
            ask();

            assertThat(isAsked()).isTrue();
            assertThat(shownToAsked).containsExactly(new ExchangeAsked(asking.getObjectId(), LEVEL));
            assertThat(shownToAsking).containsExactly(about(MessageKey.YOU_HAVE_REQUESTED_A_TRADE_WITH_C1, "Asked"));
        }

        @Test
        void ask_shouldBeRefused_whenNobodyIsThere() {
            ExchangeRequestTest.this.ask(1);

            assertRefusedWith(MessageShown.of(MessageKey.INVALID_TARGET));
        }

        @Test
        void ask_shouldBeRefused_whenTheTwoMayNotExchange() {
            refusals.when(() -> ExchangeRefusals.of(asking, asked)).thenReturn(REFUSAL);

            ask();

            assertRefusedWith(REFUSAL);
        }

        @Test
        void ask_shouldBeRefused_andNotCountForTheLimit_whileTheOtherIsBusy() {
            final Player other = players.enter("Other");
            WorldLoopExtension.runInPass(() -> PlayerRequests.ask(other, asked, new FriendInvitation()));

            ask();

            assertThat(shownToAsking)
                    .containsExactly(
                            MessageShown.of(
                                    MessageKey.C1_IS_ON_ANOTHER_TASK_PLEASE_TRY_AGAIN_LATER,
                                    new MessageParam.Text("Asked")),
                            ActionCancelled.INSTANCE);
            assertThat(shownToAsked).isEmpty();
            verify(limits, never()).admits(any());
        }

        @Test
        void ask_shouldNotDisturb_whoRefusesExchanges() {
            exchanges.when(() -> Exchanges.isRefusing(asked)).thenReturn(true);

            ask();

            assertRefusedWith(ServerTextShown.of(ServerText.TRADE_PARTNER_REFUSES_TRADES));
        }

        @Test
        void ask_shouldOpenNoMoreQuestionsThanTheLimitAdmits() {
            when(limits.admits(PacketLimit.QUESTION)).thenReturn(true, true, true, false);

            for (int i = 0; i < 10; i++) {
                ask();
                answer(false);
            }

            assertThat(shownToAsked).filteredOn(ExchangeAsked.class::isInstance).hasSize(3);
        }
    }

    @Nested
    class Answer {
        @BeforeEach
        void asked() {
            ask(asked.getObjectId());
            shownToAsking.clear();
            shownToAsked.clear();
        }

        @Test
        void answer_shouldOpenTheExchange() {
            answer(true);

            exchanges.verify(() -> Exchanges.open(asking, asked));
        }

        @Test
        void answer_shouldTellTheOneWhoAsked_whenDenied() {
            answer(false);

            exchanges.verify(() -> Exchanges.open(any(), any()), never());
            assertThat(shownToAsking).containsExactly(about(MessageKey.C1_HAS_DENIED_YOUR_REQUEST_TO_TRADE, "Asked"));
            assertThat(shownToAsked).isEmpty();
        }

        @Test
        void answer_shouldCloseTheQuestion_whenNobodyAsksAnyMore() {
            answer(false);
            shownToAsked.clear();

            answer(true);

            assertThat(shownToAsked)
                    .containsExactly(new ExchangeClosed(false), MessageShown.of(MessageKey.PLAYER_NOT_ONLINE));
        }

        // #480: the one who asked has opened a store since.
        @Test
        void answer_shouldOpenNothing_whenTheConditionsOfTheRequestNoLongerHold() {
            refusals.when(() -> ExchangeRefusals.of(asked, asking)).thenReturn(REFUSAL);

            answer(true);

            exchanges.verify(() -> Exchanges.open(any(), any()), never());
            assertThat(shownToAsking).containsExactly(about(MessageKey.C1_HAS_DENIED_YOUR_REQUEST_TO_TRADE, "Asked"));
            assertThat(shownToAsked).containsExactly(REFUSAL);
        }
    }
}
