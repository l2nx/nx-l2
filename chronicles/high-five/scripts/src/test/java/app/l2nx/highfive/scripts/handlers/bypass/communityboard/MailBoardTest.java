/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.bypass.communityboard;

import static app.l2nx.highfive.scripts.handlers.bypass.communityboard.BoardPackets.page;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.html.ClientCommand;
import app.l2nx.highfive.html.ClientCommand.OpenBoard;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.File;
import java.io.IOException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MailBoardTest {
    // What the High Five client sends for its button.
    private static final String BUTTON = "_maillist_0_1_0_";

    private final Player player = mock(Player.class);
    private final MailBoard board = new MailBoard();
    private File datapackRoot;
    private boolean boardEnabled;

    @BeforeEach
    void registerTheBoard() throws IOException {
        datapackRoot = ServerConfig.DATAPACK_ROOT;
        // The tests run in the datapack folder, the way the server reads its html.
        ServerConfig.DATAPACK_ROOT = new File(".").getCanonicalFile();
        boardEnabled = GeneralConfig.ENABLE_COMMUNITY_BOARD;
        GeneralConfig.ENABLE_COMMUNITY_BOARD = true;
        // The prefix of a player without a language of their own.
        when(player.getHtmlPrefix()).thenReturn("");
        when(player.getDialogs()).thenReturn(new DialogWindows());
        WorldLoopExtension.runInPass(() -> CommunityBoardHandler.getInstance().registerHandler(board));
    }

    @AfterEach
    void removeTheBoard() {
        WorldLoopExtension.runInPass(() -> CommunityBoardHandler.getInstance().removeHandler(board));
        GeneralConfig.ENABLE_COMMUNITY_BOARD = boardEnabled;
        ServerConfig.DATAPACK_ROOT = datapackRoot;
    }

    @Nested
    class MailTab {
        @Test
        void handleParseCommand_shouldShowTheMailPage_whenTheClientSendsItsMailTab() {
            final String expected = WorldLoopExtension.callInPass(
                    () -> HtmCache.getInstance().getHtm(player, "data/html/CommunityBoard/mail.html"));

            WorldLoopExtension.runInPass(() -> CommunityBoardHandler.getInstance()
                    .handleParseCommand(((OpenBoard) ClientCommand.parse(BUTTON)).command(), player));

            assertThat(expected).as("mail page in the datapack").isNotNull();
            assertThat(page(player)).isEqualTo(expected);
        }
    }
}
