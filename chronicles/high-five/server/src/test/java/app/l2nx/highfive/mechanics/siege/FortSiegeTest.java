/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeAggregate;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class FortSiegeTest {
    private static final int FORT_ID = 101;
    private static final int CLAN_ID = 268_435_457;
    private static final long FEE = 250_000;

    private final Fort fort = mock(Fort.class);
    private final FortSiegeManager fortSieges = mock(FortSiegeManager.class);
    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 20, 1_000);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private final long maxAdena = PlayerConfig.MAX_ADENA;
    private FortSiege siege;

    @BeforeEach
    void loadSiege() {
        PlayerConfig.MAX_ADENA = 1_000_000;
        bind(FortSiegeManager.class, FortSiegeManager::getInstance, fortSieges);
        bind(FortManager.class, FortManager::getInstance, mock(FortManager.class));
        bind(TerritoryWarManager.class, TerritoryWarManager::getInstance, mock(TerritoryWarManager.class));
        final Calendar siegeDate = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        siegeDate.setTimeInMillis(
                ClockBridgeExtension.WALL_START.plus(Duration.ofHours(2)).toEpochMilli());
        when(fort.getSiegeDate()).thenReturn(siegeDate);
        when(fort.getResidenceId()).thenReturn(FORT_ID);
        when(fortSieges.getAttackerMaxClans()).thenReturn(500);
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(CLAN_ID);
        when(player.getClan()).thenReturn(clan);
        WorldLoopExtension.runInPass(() -> items.hold(player.getInventory(), items.adena(), FEE));
        siege = WorldLoopExtension.callInPass(() -> new FortSiege(fort));
        when(fort.getSiege()).thenReturn(siege);
    }

    @AfterEach
    void releaseBridges() {
        PlayerConfig.MAX_ADENA = maxAdena;
        bridges.forEach(MockedStatic::close);
        items.close();
    }

    private long adenaLeft() {
        return WorldLoopExtension.callInPass(player.getInventory()::getAdena);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    @Nested
    class AddAttacker {
        @Test
        void addAttacker_shouldRefundAndReportTheFailure_whenThePaidRegistrationIsNotSaved() {
            when(fortSieges.saveSiegeClan(FORT_ID, CLAN_ID)).thenReturn(false);

            final int actual = WorldLoopExtension.callInPass(() -> siege.addAttacker(player, true));

            assertThat(actual).isEqualTo(3);
            assertThat(adenaLeft()).isEqualTo(FEE);
            assertThat(WorldLoopExtension.callInPass(() -> siege.getAttackerClan(CLAN_ID)))
                    .isNull();
        }

        @Test
        void addAttacker_shouldReportTheFailure_whenTheUnpaidRegistrationIsNotSaved() {
            when(fortSieges.saveSiegeClan(FORT_ID, CLAN_ID)).thenReturn(false);

            final int actual = WorldLoopExtension.callInPass(() -> siege.addAttacker(player, false));

            assertThat(actual).isEqualTo(3);
            assertThat(adenaLeft()).isEqualTo(FEE);
        }

        @Test
        void addAttacker_shouldKeepTheFee_whenTheRegistrationIsSaved() {
            when(fortSieges.saveSiegeClan(FORT_ID, CLAN_ID)).thenReturn(true);

            final int actual = WorldLoopExtension.callInPass(() -> siege.addAttacker(player, true));

            assertThat(actual).isEqualTo(4);
            assertThat(adenaLeft()).isZero();
            assertThat(WorldLoopExtension.callInPass(() -> siege.getAttackerClan(CLAN_ID)))
                    .isNotNull();
        }

        /** A stop of the server between the two would leave a clan that has paid and is not registered. */
        @Test
        void addAttacker_shouldSaveTheFeeWithTheRegistrationAndTheDate() {
            final UUID siegeId = AggregateIds.named(FortSiegeAggregate.TYPE, FORT_ID);
            final UUID fortId = EntityIds.next();
            when(fort.getPersistentId()).thenReturn(fortId);
            when(fortSieges.saveSiegeClan(FORT_ID, CLAN_ID)).thenAnswer(_ -> {
                WorldPartition.writeBehind().join(siegeId);
                return true;
            });

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                siege.addAttacker(player, true);
                final WriteBehind saving = WorldPartition.writeBehind();
                return List.of(
                        saving.isLinked(
                                items.registry().findId(player.getObjectId()).orElseThrow()),
                        saving.isLinked(siegeId),
                        saving.isLinked(fortId));
            });

            assertThat(actual).containsExactly(true, true, true);
        }
    }

    @Nested
    class RemoveAttacker {
        private static final int OTHER_ID = CLAN_ID + 1;

        @Test
        void removeAttacker_shouldTakeTheFlagsOfThatClanOnly() {
            when(fortSieges.saveSiegeClan(anyInt(), anyInt())).thenReturn(true);
            when(fortSieges.checkIsRegistered(any(), anyInt())).thenReturn(true);
            when(fortSieges.findSiegeClanIds(FORT_ID)).thenReturn(List.of(OTHER_ID));
            final Clan other = mock(Clan.class);
            when(other.getId()).thenReturn(OTHER_ID);
            final Player leader = mock(Player.class);
            when(leader.getClan()).thenReturn(other);
            final Npc flag = mock(Npc.class);
            final Npc otherFlag = mock(Npc.class);

            final Set<Npc> actual = WorldLoopExtension.callInPass(() -> {
                siege.addAttacker(player, false);
                siege.addAttacker(leader, false);
                siege.getAttackerClan(CLAN_ID).addFlag(flag);
                siege.getAttackerClan(OTHER_ID).addFlag(otherFlag);
                siege.removeAttacker(player.getClan());
                assertThat(siege.getAttackerClan(CLAN_ID)).isNull();
                return siege.getAttackerClan(OTHER_ID).getFlag();
            });

            assertThat(actual).containsExactly(otherFlag);
            verify(flag).decayMe();
            verify(otherFlag, never()).decayMe();
        }
    }

    @Nested
    class GetAttackerClans {
        @Test
        void getAttackerClans_shouldReturnACopy_whenTheClanIsRemovedAfterwards() {
            when(fortSieges.saveSiegeClan(FORT_ID, CLAN_ID)).thenReturn(true);

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                siege.addAttacker(player, false);
                final Collection<SiegeClan> attackers = siege.getAttackerClans();
                siege.clearSiegeClan();
                return attackers.stream().map(SiegeClan::getClanId).toList();
            });

            assertThat(actual).containsExactly(CLAN_ID);
        }

        @Test
        void getAttackerClans_shouldBeReadOnly() {
            assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                            () -> siege.getAttackerClans().clear()))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }
}
