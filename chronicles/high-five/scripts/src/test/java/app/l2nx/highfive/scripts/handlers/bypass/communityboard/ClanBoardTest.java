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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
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
        when(member.getDialogs()).thenReturn(new DialogWindows());
        final ClanTable clans = mock(ClanTable.class);
        when(clans.getClan(CLAN)).thenReturn(clan);

        try (MockedStatic<ClanTable> table = mockStatic(ClanTable.class)) {
            table.when(ClanTable::getInstance).thenReturn(clans);
            WorldLoopExtension.runInPass(() -> new ClanBoard().onCommand("_bbsclan_clannotice_edit;" + CLAN, member));
        }

        assertThat(page(member)).contains("Siege at eight").doesNotContain("=\"bypass Script");
    }
}
