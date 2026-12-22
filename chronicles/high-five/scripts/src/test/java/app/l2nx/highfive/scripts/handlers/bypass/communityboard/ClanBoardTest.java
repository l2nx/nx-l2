/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.bypass.communityboard;

import static app.l2nx.highfive.scripts.handlers.bypass.communityboard.BoardPackets.page;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanBoardTest {
    private static final int CLAN = 268_300_100;

    @Test
    void onCommand_shouldShowTheNoticeAsText_whenItIsWrittenAsAnAction() {
        final Clan clan = mock(Clan.class);
        when(clan.getLevel()).thenReturn(2);
        when(clan.isNoticeEnabled()).thenReturn(true);
        when(clan.getNotice()).thenReturn("Siege at eight =\"bypass Script $\"");
        final Player member = mock(Player.class);
        when(member.getClanId()).thenReturn(CLAN);
        when(member.getClan()).thenReturn(clan);
        final ClanTable clans = mock(ClanTable.class);
        when(clans.getClan(CLAN)).thenReturn(clan);

        try (MockedStatic<ClanTable> table = mockStatic(ClanTable.class)) {
            table.when(ClanTable::getInstance).thenReturn(clans);
            WorldLoopExtension.runInPass(() -> new ClanBoard().onCommand("_bbsclan_clannotice_edit;" + CLAN, member));
        }

        assertThat(page(member)).contains("Siege at eight").doesNotContain("=\"bypass Script");
    }

    @ParameterizedTest
    @CsvSource({"Name, DRAG, Dragons", "Ruler, bob, Wolves"})
    void writeCommunityBoardCommand_shouldShowTheClansThatMatch(String field, String text, String expected) {
        final Player player = mock(Player.class);
        final ClanTable clans = mock(ClanTable.class);
        final List<Clan> all = List.of(clan(1, "Dragons", "Alice"), clan(2, "Wolves", "Bobby"));
        when(clans.getClans()).thenReturn(all);

        runWith(clans, () -> {
            final ClanBoard board = new ClanBoard();
            board.onCommand("_bbsclan_clanlist", player);
            assertThat(DialogWindows.admitsForm(player, "Clan", "Find", "_", text, field, field))
                    .isTrue();
            board.writeCommunityBoardCommand(player, "Find", "_", text, field, field);
        });

        assertThat(List.of("Dragons", "Wolves"))
                .filteredOn(page(player)::contains)
                .containsExactly(expected);
    }

    @Test
    void onCommand_shouldShowEveryClanOnOnePageOnly() {
        final Player player = mock(Player.class);
        final ClanTable clans = mock(ClanTable.class);
        final List<Clan> all = IntStream.rangeClosed(1, 15)
                .mapToObj(id -> clan(id, "Clan" + id + "x", "Leader"))
                .toList();
        when(clans.getClans()).thenReturn(all);

        runWith(clans, () -> new ClanBoard().onCommand("_bbsclan_clanlist;2", player));

        assertThat(page(player)).contains("Clan15x").doesNotContain("Clan14x", "_bbsclan_clanlist;3");
    }

    private static void runWith(ClanTable clans, Runnable action) {
        try (MockedStatic<ClanTable> table = mockStatic(ClanTable.class)) {
            table.when(ClanTable::getInstance).thenReturn(clans);
            WorldLoopExtension.runInPass(action::run);
        }
    }

    private static Clan clan(int id, String name, String leader) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(id);
        when(clan.getName()).thenReturn(name);
        when(clan.getLeaderName()).thenReturn(leader);
        return clan;
    }
}
