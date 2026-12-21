/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.enums.HtmlActionScope;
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
import org.mockito.MockedStatic;

// A real Player needs the static data and the database; the mock runs the real html action cache on the collections
// installed here, so the board pages register their write forms the way they do in game.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestBBSwriteTest {
    private static final String NOTICE_FORM = "<MultiEdit var =\"Content\" width=610 height=100>"
            + "<button value=\"&$140;\" action=\"Write Notice Set _ Content Content Content\">";
    private static final String SEARCH_FORM = "<combobox width=65 var=keyword list=\"Name;Ruler\">"
            + "<edit var = \"Search\" width=130 height=11 length=\"16\">"
            + "<button value=\"&$420;\" action=\"Write 5 -1 0 Search keyword keyword\">";

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);
    private final GameClient client = mock(GameClient.class);
    private final FloodProtectors floodProtectors = mock(FloodProtectors.class);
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

        when(floodProtectors.canUseServerBypass()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);

        boardHandler = mockStatic(CommunityBoardHandler.class);
        boardHandler.when(CommunityBoardHandler::getInstance).thenReturn(boards);
    }

    @AfterEach
    void closeStatics() {
        boardHandler.close();
    }

    @Nested
    class BoardWrite {
        @Test
        void run_shouldNotReachTheBoard_whenTheServerNeverSentTheWriteForm() {
            WorldLoopExtension.runInPass(() -> write("Notice", "Set", "_", "planted", "planted", "planted"));

            verifyNoWrite();
        }

        @Test
        void run_shouldReachTheBoard_whenTheIssuedFormCarriesThePlayersInput() {
            WorldLoopExtension.runInPass(() -> {
                HtmlUtil.sendCBHtml(player, NOTICE_FORM, "old notice");
                write("Notice", "Set", "_", "new notice", "new notice", "new notice");
            });

            verify(boards).handleWriteCommand(player, "Notice", "Set", "_", "new notice", "new notice", "new notice");
        }

        @Test
        void run_shouldReachTheBoard_whenTheFormNamesItsInputsQuotedAndUnquoted() {
            WorldLoopExtension.runInPass(() -> {
                HtmlUtil.sendCBHtml(player, SEARCH_FORM);
                write("5", "-1", "0", "Giran Knights", "Name", "Name");
            });

            verify(boards).handleWriteCommand(player, "5", "-1", "0", "Giran Knights", "Name", "Name");
        }

        @Test
        void run_shouldNotReachTheBoard_whenAFixedArgumentDiffersFromTheIssuedForm() {
            WorldLoopExtension.runInPass(() -> {
                HtmlUtil.sendCBHtml(player, NOTICE_FORM, "old notice");
                write("Notice", "Del", "_", "new notice", "new notice", "new notice");
            });

            verifyNoWrite();
        }

        @Test
        void run_shouldNotReachTheBoard_whenTheFloodProtectorRefuses() {
            when(floodProtectors.canUseServerBypass()).thenReturn(false);

            WorldLoopExtension.runInPass(() -> {
                HtmlUtil.sendCBHtml(player, NOTICE_FORM, "old notice");
                write("Notice", "Set", "_", "new notice", "new notice", "new notice");
            });

            verifyNoWrite();
        }
    }

    private void verifyNoWrite() {
        verify(boards, never())
                .handleWriteCommand(
                        any(), anyString(), anyString(), anyString(), anyString(), anyString(), anyString());
    }

    private void write(String url, String... args) {
        final ByteBuf frame = Unpooled.buffer();
        writeString(frame, url);
        for (String arg : args) {
            writeString(frame, arg);
        }
        final RequestBBSwrite packet = new RequestBBSwrite();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }

    private static void writeString(ByteBuf frame, String value) {
        frame.writeCharSequence(value, StandardCharsets.UTF_16LE);
        frame.writeShortLE(0);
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
