/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.vehicles.ClanAirships;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Messages;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.vehicle.AirShipManager;
import app.l2nx.highfive.vehicle.AirshipDock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanAirshipsTest {
    private static final int CONTROLLER = 32_604;
    private static final AirshipDock DOCK = ClanAirships.DOCKS.get(CONTROLLER);
    private static final int CLAN = 7;

    private final AirShipManager airships = mock(AirShipManager.class);
    private final ScriptPlay play =
            new ScriptPlay(new ClanAirships(airships, mock(Speech.class), mock(Messages.class)));
    private final Player player = play.player();

    @BeforeEach
    void aClanWithALicenseBeforeAFreeDock() {
        when(player.hasAccess(ClanAccess.ACCESS_AIRSHIP)).thenReturn(true);
        when(player.getClanId()).thenReturn(CLAN);
        when(airships.hasAirShipLicense(CLAN)).thenReturn(true);
        when(airships.isFree(DOCK)).thenReturn(true);
        when(airships.paySummon(any(), any(), any())).thenReturn(true);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void summon_shouldTakeNothing_whileAnotherAirshipIsOnItsWayToTheDock() {
        when(airships.isFree(DOCK)).thenReturn(false);

        play.click(player, CONTROLLER, "summon");

        verify(player).tell(MessageKey.ANOTHER_AIRSHIP_HAS_ALREADY_BEEN_SUMMONED_PLEASE_TRY_AGAIN_LATER);
        verify(airships, never()).paySummon(any(), any(), any());
        verify(airships, never()).summon(any(), anyInt());
    }

    @Test
    void summon_shouldBringTheAirshipIntoTheDock_forFiveStarstones() {
        play.click(player, CONTROLLER, "summon");

        verify(airships)
                .paySummon(eq(player), argThat(price -> (price.getId() == 13_277) && (price.getCount() == 5)), any());
        verify(airships).summon(DOCK, CLAN);
    }

    @Test
    void summon_shouldBringNoAirship_whenTheStonesAreMissing() {
        when(airships.paySummon(any(), any(), any())).thenReturn(false);

        play.click(player, CONTROLLER, "summon");

        verify(airships, never()).summon(any(), anyInt());
    }
}
