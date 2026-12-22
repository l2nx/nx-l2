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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.player.RequestKind;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.exchange.ExchangeRefusals;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.exchange.view.ExchangeAsked;
import app.l2nx.highfive.exchange.view.ExchangeClosed;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class ExchangeRequestTest {
    private static final int ASKING = 1;
    private static final int LEVEL = 85;
    private static final int ASKED = 2;
    private static final MessageShown REFUSAL = MessageShown.of(
            MessageKey.WHILE_OPERATING_A_PRIVATE_STORE_OR_WORKSHOP_YOU_CANNOT_DISCARD_DESTROY_OR_TRADE_AN_ITEM);

    private final List<ViewEvent> shownToAsking = new ArrayList<>();
    private final List<ViewEvent> shownToAsked = new ArrayList<>();
    private final Player asking = player(ASKING, "Asking", shownToAsking);
    private final Player asked = player(ASKED, "Asked", shownToAsked);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final MockedStatic<World> world = mockStatic(World.class);
    private final MockedStatic<ExchangeRefusals> refusals = mockStatic(ExchangeRefusals.class);
    private final MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class);
    private final MockedStatic<BlockList> blocked = mockStatic(BlockList.class);

    private static Player player(int handle, String name, List<ViewEvent> shown) {
        final Player player = mock(Player.class);
        final ClientPort port = mock(ClientPort.class);
        doAnswer(call -> shown.add(call.getArgument(0))).when(port).emit(any());
        when(player.getPort()).thenReturn(port);
        when(player.getObjectId()).thenReturn(handle);
        when(player.getName()).thenReturn(name);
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
        world.when(() -> World.getPlayer(ASKED)).thenReturn(asked);
        refusals.when(() -> ExchangeRefusals.about(any(), any())).thenCallRealMethod();
    }

    @AfterEach
    void close() {
        List.of(world, refusals, exchanges, blocked).forEach(MockedStatic::close);
    }

    private static MessageShown about(MessageKey message, String name) {
        return MessageShown.of(message, new MessageParam.PlayerName(name));
    }

    @Nested
    class Ask {
        private final AskForExchangeHandler handler = new AskForExchangeHandler();

        private void ask() {
            handler.handle(asking, new AskForExchange(ASKED));
        }

        private void assertRefusedWith(ViewEvent reason) {
            assertThat(shownToAsking).containsExactly(reason, ActionCancelled.INSTANCE);
            assertThat(shownToAsked).isEmpty();
            verify(asking, never()).onTransactionRequest(any(), any());
        }

        @Test
        void context_shouldBeThePlayerInTheWorld() {
            assertThat(handler.context()).isSameAs(GameContexts.WORLD);
        }

        @Test
        void ask_shouldOpenTheQuestionForTheOther() {
            ask();

            verify(asking).onTransactionRequest(asked, RequestKind.EXCHANGE);
            assertThat(shownToAsked).containsExactly(new ExchangeAsked(ASKING, LEVEL));
            assertThat(shownToAsking).containsExactly(about(MessageKey.YOU_HAVE_REQUESTED_A_TRADE_WITH_C1, "Asked"));
        }

        @Test
        void ask_shouldBeRefused_whenNobodyIsThere() {
            world.when(() -> World.getPlayer(ASKED)).thenReturn(null);

            ask();

            assertRefusedWith(MessageShown.of(MessageKey.INVALID_TARGET));
        }

        @Test
        void ask_shouldBeRefused_whenTheTwoMayNotExchange() {
            refusals.when(() -> ExchangeRefusals.of(asking, asked)).thenReturn(REFUSAL);

            ask();

            assertRefusedWith(REFUSAL);
        }

        @Test
        void ask_shouldBeRefused_whenOneOfThemIsBusy() {
            when(asking.isProcessingRequest()).thenReturn(true);
            ask();
            assertRefusedWith(MessageShown.of(MessageKey.YOU_ARE_ALREADY_TRADING_WITH_SOMEONE));

            shownToAsking.clear();
            when(asking.isProcessingRequest()).thenReturn(false);
            when(asked.isProcessingRequest()).thenReturn(true);
            ask();
            assertRefusedWith(
                    about(MessageKey.C1_IS_ALREADY_TRADING_WITH_ANOTHER_PERSON_PLEASE_TRY_AGAIN_LATER, "Asked"));
        }

        @Test
        void ask_shouldBeRefused_whenTheOtherHasBlockedThePlayer() {
            blocked.when(() -> BlockList.isBlocked(asked, asking)).thenReturn(true);

            ask();

            assertRefusedWith(MessageShown.of(
                    MessageKey.S1_HAS_PLACED_YOU_ON_HIS_HER_IGNORE_LIST, new MessageParam.Text("Asked")));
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
            }

            verify(asking, times(3)).onTransactionRequest(asked, RequestKind.EXCHANGE);
            assertThat(shownToAsked).hasSize(3);
        }
    }

    @Nested
    class Answer {
        private final AnswerExchangeHandler handler = new AnswerExchangeHandler();

        @BeforeEach
        void asked() {
            when(asked.getActiveRequester(RequestKind.EXCHANGE)).thenReturn(asking);
        }

        @Test
        void answer_shouldOpenTheExchange() {
            handler.handle(asked, new AnswerExchange(true));

            exchanges.verify(() -> Exchanges.open(asking, asked));
            verify(asked).setActiveRequester(null);
            verify(asking).onTransactionResponse();
        }

        @Test
        void answer_shouldTellTheOneWhoAsked_whenDenied() {
            handler.handle(asked, new AnswerExchange(false));

            exchanges.verify(() -> Exchanges.open(any(), any()), never());
            assertThat(shownToAsking).containsExactly(about(MessageKey.C1_HAS_DENIED_YOUR_REQUEST_TO_TRADE, "Asked"));
            assertThat(shownToAsked).isEmpty();
        }

        @Test
        void answer_shouldCloseTheQuestion_whenNobodyAsksAnyMore() {
            when(asked.getActiveRequester(RequestKind.EXCHANGE)).thenReturn(null);

            handler.handle(asked, new AnswerExchange(true));

            assertThat(shownToAsked)
                    .containsExactly(new ExchangeClosed(false), MessageShown.of(MessageKey.PLAYER_NOT_ONLINE));
        }

        // #480: the one who asked has opened a store since.
        @Test
        void answer_shouldOpenNothing_whenTheConditionsOfTheRequestNoLongerHold() {
            refusals.when(() -> ExchangeRefusals.of(asked, asking)).thenReturn(REFUSAL);

            handler.handle(asked, new AnswerExchange(true));

            exchanges.verify(() -> Exchanges.open(any(), any()), never());
            assertThat(shownToAsking).containsExactly(about(MessageKey.C1_HAS_DENIED_YOUR_REQUEST_TO_TRADE, "Asked"));
            assertThat(shownToAsked).containsExactly(REFUSAL);
        }
    }
}
