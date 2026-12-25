/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.village_master.ClanMaster;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clan.ClanSubunitManagement;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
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
class ClanMasterTest {
    private static final int HANARIN = 32_191;

    /** Who may, and what it costs, is asked behind it. */
    @Test
    void reinforce_shouldNameTheOrder_andShowNoPage() {
        try (ScriptPlay play = new ScriptPlay(new ClanMaster());
                MockedStatic<ClanSubunitManagement> management = mockStatic(ClanSubunitManagement.class)) {
            final Player leader = play.player();

            play.click(leader, HANARIN, "reinforce 1001");

            management.verify(() -> ClanSubunitManagement.reinforce(leader, 1001));
            assertThat(play.pagesOf(leader)).isEmpty();
        }
    }

    @ParameterizedTest(name = "{1}, leads: {0}")
    @CsvSource({
        "true, 9000-03.htm, 9000-03.htm",
        "false, 9000-03.htm, 9000-03-no.htm",
        "false, 9000-15.htm, 9000-07-no.htm",
        "false, 9000-14.htm, 9000-14.htm"
    })
    void page_shouldBeRefusedToWhoeverLeadsNoClan(boolean leads, String asked, String shown) {
        try (ScriptPlay play = new ScriptPlay(new ClanMaster())) {
            final Player player = play.player();
            when(player.isClanLeader()).thenReturn(leads);

            play.click(player, HANARIN, asked);

            assertThat(play.pagesOf(player)).containsExactly(shown);
        }
    }
}
