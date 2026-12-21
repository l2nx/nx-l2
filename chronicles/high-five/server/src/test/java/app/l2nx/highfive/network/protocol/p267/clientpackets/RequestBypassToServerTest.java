/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.html.HtmlActionScope;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.HtmlUtil;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

// A real Player needs the static data and the database; the mock runs the real html action cache on the collections
// installed here, so the board pages register their bypasses the way they do in game.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestBypassToServerTest {
    private final Player player = mock(Player.class, CALLS_REAL_METHODS);
    private final GameClient client = mock(GameClient.class);
    private final CommunityBoardHandler boards = mock(CommunityBoardHandler.class);
    private MockedStatic<CommunityBoardHandler> boardHandler;

    @BeforeEach
    void playerWithAnEmptyActionCache() {
        final List<?>[] caches = new List<?>[HtmlActionScope.values().length];
        for (int i = 0; i < caches.length; i++) {
            caches[i] = new ArrayList<String>();
        }
        install("htmlActionCaches", caches);
        install("htmlActionOriginObjectIds", new int[HtmlActionScope.values().length]);
        doReturn(false).when(player).hasListener(any(EventType.class));

        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canUseServerBypass()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);

        boardHandler = mockStatic(CommunityBoardHandler.class);
        boardHandler.when(CommunityBoardHandler::getInstance).thenReturn(boards);
        when(boards.isCommunityBoardCommand(anyString())).thenAnswer(invocation -> {
            final String command = invocation.getArgument(0);
            return command.startsWith("_bbs")
                    || command.startsWith("bbs")
                    || command.startsWith("_maillist")
                    || command.startsWith("_friendlist");
        });
    }

    @AfterEach
    void closeStatics() {
        boardHandler.close();
    }

    @Test
    void run_shouldNotReachTheItem_whenNoPageOfferedTheItemBypass() {
        WorldLoopExtension.runInPass(() -> bypass("item_268435456_Script Q00464_Oath"));

        verify(player, never()).getInventory();
    }

    @Nested
    class BoardBypass {
        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"_bbsmultisell;600010,merchant/main", "_bbstop;../../config/General.ini", "bbs_x"})
        void run_shouldNotReachTheBoard_whenTheServerNeverSentTheBypass(String command) {
            WorldLoopExtension.runInPass(() -> bypass(command));

            verify(boards, never()).handleParseCommand(any(), any());
        }

        @Test
        void run_shouldNotReachTheBoard_whenTheBypassWasOnAPreviousBoardPage() {
            WorldLoopExtension.runInPass(() -> {
                HtmlUtil.sendCBHtml(player, "<a action=\"bypass _bbsteleport;Giran\">Giran</a>");
                HtmlUtil.sendCBHtml(player, "<a action=\"bypass _bbsteleport;Aden\">Aden</a>");
                bypass("_bbsteleport;Giran");
            });

            verify(boards, never()).handleParseCommand(any(), any());
        }

        @Test
        void run_shouldNotReachTheBoard_whenTheMailBoardBypassWasNeverSent() {
            WorldLoopExtension.runInPass(() -> bypass("_maillist_0_1_0_"));

            verify(boards, never()).handleParseCommand(any(), any());
        }

        @Test
        void run_shouldReachTheBoard_whenTheBoardPageSentTheBypass() {
            WorldLoopExtension.runInPass(() -> {
                HtmlUtil.sendCBHtml(player, "<a action=\"bypass -h _bbsteleport;Giran\">Giran</a>");
                bypass("_bbsteleport;Giran");
            });

            verify(boards).handleParseCommand("_bbsteleport;Giran", player);
        }

        @Test
        void run_shouldReachTheBoard_whenAFormFillsTheInputAfterTheIssuedPrefix() {
            WorldLoopExtension.runInPass(() -> {
                HtmlUtil.sendCBHtml(player, "<button value=\"Search\" action=\"bypass _bbs_search_item $itemname\">");
                bypass("_bbs_search_item Blessed Scroll");
            });

            verify(boards).handleParseCommand("_bbs_search_item Blessed Scroll", player);
        }

        @Test
        void run_shouldNotReachTheBoard_whenTheInputExtendsTheLastIssuedArgument() {
            WorldLoopExtension.runInPass(() -> {
                HtmlUtil.sendCBHtml(player, "<button value=\"Page\" action=\"bypass _bbs_search_drop 57 1 $page\">");
                bypass("_bbs_search_drop 57 1234");
            });

            verify(boards, never()).handleParseCommand(anyString(), any());
        }

        @Test
        void validateHtmlAction_shouldRefuseTheBypass_whenItExtendsAnIssuedWriteForm() {
            final int[] actual = new int[1];
            WorldLoopExtension.runInPass(() -> {
                HtmlUtil.sendCBHtml(
                        player,
                        "<MultiEdit var =\"Content\"><button action=\"Write Notice Set _ Content Content Content\">");
                actual[0] = player.validateHtmlAction("Write Notice Set _ $ $ planted");
            });

            assertThat(actual[0]).isEqualTo(-1);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(
                strings = {
                    "_bbshome",
                    "_bbsgetfav",
                    "_bbsloc",
                    "_bbsclan",
                    "_bbsmemo",
                    "_maillist",
                    "_friendlist",
                    "bbs_add_fav"
                })
        void run_shouldReachTheBoard_whenTheClientSendsItsOwnBoardTab(String tab) {
            WorldLoopExtension.runInPass(() -> bypass(tab));

            verify(boards).handleParseCommand(tab, player);
        }

        @Test
        void run_shouldNotReachTheBoard_whenATabCarriesArguments() {
            WorldLoopExtension.runInPass(() -> bypass("_bbsloc;5"));

            verify(boards, never()).handleParseCommand(any(), any());
        }
    }

    private void bypass(String command) {
        final ByteBuf frame = Unpooled.buffer();
        frame.writeCharSequence(command, StandardCharsets.UTF_16LE);
        frame.writeShortLE(0);
        final RequestBypassToServer packet = new RequestBypassToServer();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }

    private void install(String name, Object value) {
        try {
            final Field field = Player.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(player, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
