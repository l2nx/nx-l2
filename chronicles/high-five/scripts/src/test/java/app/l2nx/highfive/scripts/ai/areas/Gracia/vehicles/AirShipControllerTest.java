/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.vehicles;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.vehicle.AirShipManager;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AirShipControllerTest {
    private static final int DOCK = 50_600;
    private static final int CLAN = 7;

    private final AirShipController controller = mock(AirShipController.class, CALLS_REAL_METHODS);
    private final AirShipManager airships = mock(AirShipManager.class);
    private final Player player = mock(Player.class);
    private final Vehicle airship = mock(Vehicle.class);
    private final MockedStatic<AirShipManager> managers = mockStatic(AirShipManager.class);
    private final MockedStatic<Items> items = mockStatic(Items.class);

    @BeforeEach
    void aClanWithAnAirshipAndItsPrice() {
        controller.dockZone = DOCK;
        managers.when(AirShipManager::getInstance).thenReturn(airships);
        when(player.hasAccess(ClanAccess.ACCESS_AIRSHIP)).thenReturn(true);
        when(player.getClanId()).thenReturn(CLAN);
        when(airships.hasAirShipLicense(CLAN)).thenReturn(true);
        when(airships.getNewAirShip(anyInt(), anyInt(), anyInt(), anyInt(), eq(CLAN)))
                .thenReturn(airship);
        items.when(() -> Items.chargeAll(any(), any(), any(), any())).thenReturn(true);
    }

    @AfterEach
    void closeStatics() {
        items.close();
        managers.close();
    }

    @Test
    void summon_shouldTakeNothing_whileAnotherAirshipIsOnItsWayToTheDock() {
        when(airships.isFree(DOCK)).thenReturn(false);

        controller.onEvent("summon", mock(Npc.class), player);

        verify(player).tell(MessageKey.ANOTHER_AIRSHIP_HAS_ALREADY_BEEN_SUMMONED_PLEASE_TRY_AGAIN_LATER);
        items.verifyNoInteractions();
        verify(airships, never()).expect(anyInt(), any());
    }

    @Test
    void summon_shouldKeepTheDockForTheNewAirship() {
        when(airships.isFree(DOCK)).thenReturn(true);

        summon();

        verify(airships).expect(DOCK, airship);
    }

    @Test
    void summon_shouldPayInOneMove() {
        when(airships.isFree(DOCK)).thenReturn(true);

        summon();

        items.verify(() -> Items.chargeAll(
                any(),
                eq(player),
                argThat((List<ItemHolder> price) -> (price.size() == 1)
                        && (price.getFirst().getId() == 13_277)
                        && (price.getFirst().getCount() == 5)),
                any()));
        verify(airships).summonPaid(CLAN);
    }

    @Test
    void summon_shouldTakeNothing_whenTheServerWentDownWithThePaidAirship() {
        when(airships.isFree(DOCK)).thenReturn(true);
        when(airships.isSummonPaid(CLAN)).thenReturn(true);

        summon();

        items.verifyNoInteractions();
        verify(airships).expect(DOCK, airship);
    }

    @Test
    void summon_shouldBringNoAirship_whenTheStonesAreMissing() {
        when(airships.isFree(DOCK)).thenReturn(true);
        items.when(() -> Items.chargeAll(any(), any(), any(), any())).thenReturn(false);

        summon();

        verify(airships, never()).summonPaid(CLAN);
        verify(airships, never()).expect(anyInt(), any());
    }

    private void summon() {
        WorldLoopExtension.runInPass(() -> controller.onEvent("summon", mock(Npc.class), player));
    }
}
