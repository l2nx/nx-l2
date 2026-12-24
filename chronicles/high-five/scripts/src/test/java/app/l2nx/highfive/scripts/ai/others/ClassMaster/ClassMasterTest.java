/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.ClassMaster;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clan.ClanGrowth;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

class ClassMasterTest {
    private final ClassMaster script = mock(ClassMaster.class, CALLS_REAL_METHODS);
    private final Player player = mock(Player.class);

    @Test
    void onEventWithoutNpc_shouldRunTheLinkOnce_andCloseThePopup() {
        ReflectionTestUtils.setField(script, "enabled", true);
        final Clan clan = mock(Clan.class);
        when(clan.getLevel()).thenReturn(5);
        when(player.getClan()).thenReturn(clan);
        when(player.isClanLeader()).thenReturn(true);
        doReturn(false).when(script).showResult(any(), any(), any());

        try (MockedStatic<ClanGrowth> growth = mockStatic(ClanGrowth.class)) {
            assertThat(script.onEventWithoutNpc("clanlevelup", player)).isTrue();

            growth.verify(() -> ClanGrowth.changeLevel(clan, 6));
        }
        verify(player).closeTutorialHtml();
        verify(script).showResult(player, "test_server_helper022c.html", null);
    }
}
