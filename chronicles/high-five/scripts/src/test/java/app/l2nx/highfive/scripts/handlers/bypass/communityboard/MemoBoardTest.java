/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.bypass.communityboard;

import static app.l2nx.highfive.scripts.handlers.bypass.communityboard.BoardPackets.page;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.communityboard.Memo;
import app.l2nx.highfive.communityboard.Memos;
import app.l2nx.highfive.communityboard.Memos.MemoPage;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ScriptText;
import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class MemoBoardTest {
    private static final Instant NOW = Instant.parse("2027-01-15T08:00:00Z");
    private static final String FORGED = "<a action=\"bypass Script Vault\">Look</a>";
    // A title that names a mark of the page.
    private static final String TITLE = "%text%" + FORGED;

    private final MemoBoard board = new MemoBoard();
    private final Memos memos = mock(Memos.class);
    private final Player player = mock(Player.class);
    private File datapackRoot;

    @BeforeEach
    void readTheDatapack() throws IOException {
        datapackRoot = ServerConfig.DATAPACK_ROOT;
        ServerConfig.DATAPACK_ROOT = new File(".").getCanonicalFile();
        when(player.getHtmlPrefix()).thenReturn("");
        final Memo memo = Memo.builder()
                .id(7)
                .title(TITLE)
                .content("arrows\n%title%" + FORGED)
                .createdAt(NOW)
                .build();
        doAnswer(call -> {
                    call.<Consumer<Optional<Memo>>>getArgument(2).accept(Optional.of(memo));
                    return null;
                })
                .when(memos)
                .find(eq(player), eq(7), any());
        doAnswer(call -> {
                    call.<Consumer<MemoPage>>getArgument(2)
                            .accept(MemoPage.builder()
                                    .memos(List.of(memo))
                                    .page(1)
                                    .pages(2)
                                    .build());
                    return null;
                })
                .when(memos)
                .list(eq(player), anyInt(), any());
    }

    @AfterEach
    void restoreTheDatapack() {
        ServerConfig.DATAPACK_ROOT = datapackRoot;
    }

    @Test
    void onCommand_shouldListTheMemos_withALinkToEach() {
        onLoop(() -> {
            board.onCommand("_bbsmemo", player);

            assertThat(offers("_bbsmemo;read;7")).isTrue();
            assertThat(offers("_bbsmemo;list;2")).isTrue();
            assertThat(offers("_bbsmemo;new")).isTrue();
            assertThat(offers("Script Vault")).isFalse();
        });
    }

    @Test
    void onCommand_shouldShowTheTextOfTheMemoAsText() {
        onLoop(() -> {
            board.onCommand("_bbsmemo;read;7", player);

            assertThat(offers("_bbsmemo;edit;7")).isTrue();
            assertThat(offers("_bbsmemo;delete;7")).isTrue();
            assertThat(offers("Script Vault")).isFalse();
        });
        assertThat(page(player)).containsOnlyOnce("arrows<br1>%title%&lt;a").contains("%text%&lt;a");
    }

    @Test
    void onCommand_shouldOpenFormsTheServerAdmits() {
        onLoop(() -> {
            board.onCommand("_bbsmemo;new", player);
            assertThat(DialogWindows.admitsForm(player, "Memo", "Create", "_", "Title", "text", "Title"))
                    .isTrue();

            board.onCommand("_bbsmemo;edit;7", player);
            assertThat(DialogWindows.admitsForm(player, "Memo", "Edit", "7", "text", "text", "text"))
                    .isTrue();
            assertThat(DialogWindows.admitsForm(player, "Memo", "Edit", "8", "text", "text", "text"))
                    .isFalse();
        });
    }

    @Test
    void writeCommunityBoardCommand_shouldStoreNoMemoWithoutATitle() {
        onLoop(() -> board.writeCommunityBoardCommand(player, "Create", "_", " ", "text", " "));

        verify(memos, never()).create(any(), any(), any(), any());
        verify(player).tell(ScriptText.MEMO_NEEDS_TITLE);
    }

    @Test
    void writeCommunityBoardCommand_shouldPassTitleAndTextOfTheForm() {
        onLoop(() -> {
            board.writeCommunityBoardCommand(player, "Create", "_", "Shopping", "arrows", "Shopping");
            board.writeCommunityBoardCommand(player, "Edit", "7", "shots", "shots", "shots");
        });

        verify(memos).create(eq(player), eq("Shopping"), eq("arrows"), any());
        verify(memos).edit(eq(player), eq(7), eq("shots"), any());
    }

    private boolean offers(String link) {
        return DialogWindows.follow(player, link) != null;
    }

    private void onLoop(Runnable action) {
        try (MockedStatic<Memos> bound = mockStatic(Memos.class)) {
            bound.when(Memos::getInstance).thenReturn(memos);
            WorldLoopExtension.runInPass(action::run);
        }
    }
}
