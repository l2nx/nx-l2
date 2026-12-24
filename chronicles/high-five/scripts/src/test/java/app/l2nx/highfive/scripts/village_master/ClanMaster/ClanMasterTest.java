/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.village_master.ClanMaster;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.highfive.clan.ClanSubunitManagement;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class ClanMasterTest {
    // The constructor registers the script with the engine; the mock runs the real handlers without it.
    private final ClanMaster script = mock(ClanMaster.class, CALLS_REAL_METHODS);
    private final Player leader = mock(Player.class);

    /** Who may, and what it costs, is asked behind it. */
    @ParameterizedTest
    @CsvSource({"reinforce 1001, 1001", "reinforce first, 0", "reinforce 99999999999, 0"})
    void onEvent_shouldReinforceTheOrder_andShowNoPage(String event, int type) {
        try (MockedStatic<ClanSubunitManagement> management = mockStatic(ClanSubunitManagement.class)) {
            assertThat(script.onEvent(event, mock(Npc.class), leader)).isNull();

            management.verify(() -> ClanSubunitManagement.reinforce(leader, type));
        }
    }
}
