/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TerritoryWardLastBlowTest {
    private static final int TERRITORY = 81;
    private static final int OTHER_TERRITORY = 82;
    private static final int WARD_NPC = 36_491 + TERRITORY;
    private static final int WARD_ITEM = 13_479 + TERRITORY;

    private final Player fighter = WorldTestObjects.player(268_439_501);
    private final Servitor servitor = mock(Servitor.class);
    private final Item held = mock(Item.class);
    private final TerritoryWarManager war = mock(TerritoryWarManager.class);
    private final app.l2nx.highfive.mechanics.siege.TerritoryWard place =
            mock(app.l2nx.highfive.mechanics.siege.TerritoryWard.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private TerritoryWard ward;

    @BeforeEach
    void fightForAnotherTerritory() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getRegion(any(ILocational.class))).thenReturn(mock(ZoneRegion.class));
        open(ZoneManager.class).when(ZoneManager::getInstance).thenReturn(zones);
        open(WalkingManager.class).when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
        open(RaidBossSpawnManager.class)
                .when(RaidBossSpawnManager::getInstance)
                .thenReturn(mock(RaidBossSpawnManager.class));
        open(TerritoryWarManager.class).when(TerritoryWarManager::getInstance).thenReturn(war);
        open(ItemTransfers.class)
                .when(() -> ItemTransfers.give(ItemProcessType.PICKUP, fighter, WARD_ITEM, 1, null))
                .thenReturn(held);
        when(war.isTWInProgress()).thenReturn(true);
        when(war.getTerritoryWard(TERRITORY)).thenReturn(place);
        when(war.getRegisteredTerritoryId(fighter)).thenReturn(OTHER_TERRITORY);
        when(place.activate(fighter, held)).thenReturn(true);
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn("Ann");
        when(fighter.getAppearance()).thenReturn(appearance);
        when(servitor.controller()).thenReturn(fighter);
        when(servitor.isPlayable()).thenReturn(true);

        ward = spy(TestNpcs.builtOnTheLoop(() -> new TerritoryWard(TestNpcs.template())));
        doReturn(WARD_NPC).when(ward).getId();
        doReturn("Gludio Ward").when(ward).getName();
        doReturn(mock(Castle.class)).when(ward).getCastle();
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
    }

    private <T> MockedStatic<T> open(Class<T> type) {
        final MockedStatic<T> opened = mockStatic(type);
        statics.add(opened);
        return opened;
    }

    private void strikeTheLastBlow(Creature killer) {
        WorldLoopExtension.runInPass(() -> ward.doDie(killer));
    }

    @ParameterizedTest(name = "by the servitor: {0}")
    @ValueSource(booleans = {true, false})
    void die_shouldGiveTheWardToTheFighter(boolean byTheServitor) {
        strikeTheLastBlow(byTheServitor ? servitor : fighter);

        verify(place).activate(fighter, held);
        verify(place, never()).spawnMe();
        verify(war)
                .announceToParticipants(
                        MessageShown.builder(MessageKey.THE_S1_WARD_HAS_BEEN_DESTROYED_C2_NOW_HAS_THE_TERRITORY_WARD)
                                .text("Gludio")
                                .player("Ann")
                                .build(),
                        0,
                        0);
    }

    @Test
    void die_shouldLeaveTheWardAtItsPlace_whenTheOwnerOfTheServitorIsDead() {
        when(fighter.isDead()).thenReturn(true);

        strikeTheLastBlow(servitor);

        verify(place).spawnMe();
        verify(place, never()).activate(any(), any());
        verifyNobodyIsTold();
    }

    /** As a rider: the ward stands up again by itself then. */
    @Test
    void die_shouldTellNobody_whenTheFighterIsRefusedTheWard() {
        when(place.activate(fighter, held)).thenReturn(false);

        strikeTheLastBlow(fighter);

        verify(place, never()).spawnMe();
        verifyNobodyIsTold();
    }

    private void verifyNobodyIsTold() {
        verify(war, never()).announceToParticipants(any(), anyInt(), anyInt());
    }
}
