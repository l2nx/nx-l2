/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.longThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.LateLeavers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.StaticObject;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeAggregate;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.repository.siege.model.FortSiegeCourse;
import app.l2nx.highfive.repository.siege.model.FortSiegeRuin;
import app.l2nx.highfive.siege.FortSiegeManager;
import app.l2nx.highfive.siege.SiegeSides;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.time.Duration;
import java.time.Instant;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class FortSiegeTest {
    private static final int FORT_ID = 101;
    private static final int CLAN_ID = 268_435_457;
    private static final long FEE = 250_000;
    private static final int DOOR = 18_220_001;

    private final Fort fort = mock(Fort.class);
    private final FortSiegeManager fortSieges = mock(FortSiegeManager.class);
    private final TerritoryWarManager war = mock(TerritoryWarManager.class);
    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 20, 1_000);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000000");
    private FortSiege siege;

    @BeforeEach
    void loadSiege() {
        bind(FortSiegeManager.class, FortSiegeManager::getInstance, fortSieges);
        bind(FortManager.class, FortManager::getInstance, mock(FortManager.class));
        bind(TerritoryWarManager.class, TerritoryWarManager::getInstance, war);
        final Calendar siegeDate = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        // From the time of the loop, which goes on from test to test.
        siegeDate.setTimeInMillis(WorldLoopExtension.callInPass(ClockBridge::wallMillis)
                + Duration.ofHours(2).toMillis());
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
        WorldLoopExtension.runInPass(() -> SiegeSides.ended(FORT_ID));
        maxAdena.close();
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

    @Test
    void isUnderWay_shouldCountTheSiegeTheServerWentDownIn_beforeItGoesOn() {
        assertThat(WorldLoopExtension.callInPass(siege::isUnderWay)).isFalse();

        when(fortSieges.getInterrupted(FORT_ID)).thenReturn(mock(InterruptedFortSiege.class));

        assertThat(WorldLoopExtension.callInPass(siege::isUnderWay)).isTrue();
        assertThat(WorldLoopExtension.callInPass(siege::isInProgress)).isFalse();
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
    class Countdown {
        private final Clan clan = mock(Clan.class);
        private final Player leader = mock(Player.class);
        private FortSiege counting;

        @BeforeEach
        void watchTheStart() {
            final ClanTable clans = mock(ClanTable.class);
            when(clans.getClan(anyInt())).thenReturn(clan);
            bind(ClanTable.class, ClanTable::getInstance, clans);
            when(clan.getId()).thenReturn(CLAN_ID);
            when(leader.getClan()).thenReturn(clan);
            when(fortSieges.saveSiegeClan(FORT_ID, CLAN_ID)).thenReturn(true);
            when(fortSieges.checkIsRegistered(any(), anyInt())).thenReturn(true);
            counting = spy(siege);
            doNothing().when(counting).startSiege();
            when(fort.getSiege()).thenReturn(counting);
        }

        /** Second by second: each step of the countdown plans the next one from its own time. */
        private static void elapse(Duration time) {
            for (long second = 0; second < time.toSeconds(); second++) {
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            }
        }

        @Test
        void addAttacker_shouldBeginTheSiegeAnHourLater_andAnnounceEachStep() {
            WorldLoopExtension.runInPass(() -> counting.addAttacker(leader, false));

            elapse(Duration.ofMinutes(60).minusSeconds(1));
            verify(counting, never()).startSiege();
            verify(fort).despawnSuspiciousMerchant();
            verify(clan, times(7)).broadcastToOnlineMembers(any(MessageShown.class));
            elapse(Duration.ofSeconds(2));

            verify(counting).startSiege();
        }

        @Test
        void addAttacker_shouldGiveAWholeHour_whenTheClanBeforeHasWithdrawnInItsOwn() {
            WorldLoopExtension.runInPass(() -> counting.addAttacker(leader, false));
            elapse(Duration.ofMinutes(30));
            WorldLoopExtension.runInPass(() -> {
                counting.removeAttacker(clan);
                counting.addAttacker(leader, false);
            });

            elapse(Duration.ofMinutes(59));
            verify(counting, never()).startSiege();
            elapse(Duration.ofMinutes(2));

            verify(counting).startSiege();
        }

        @Test
        void addAttacker_shouldCountDownToNothing_whenTheSiegeIsOn() {
            counting.inProgress = true;

            WorldLoopExtension.runInPass(() -> counting.addAttacker(leader, false));
            elapse(Duration.ofMinutes(61));

            verify(clan, never()).broadcastToOnlineMembers(any(MessageShown.class));
            verify(counting, never()).startSiege();
        }

        private void restartsAfter(long siegeDate) {
            final Calendar date = Calendar.getInstance();
            date.setTimeInMillis(siegeDate);
            when(fort.getSiegeDate()).thenReturn(date);
            when(fortSieges.findSiegeClanIds(FORT_ID)).thenReturn(List.of(CLAN_ID));
            WorldLoopExtension.runInPass(counting::checkAutoTask);
        }

        /** The second case: a territory war, begun half an hour ago, goes on for another ninety minutes. */
        @ParameterizedTest(name = "a war of {0} minutes: {1} minutes")
        @CsvSource({"0, 60", "120, 90"})
        void checkAutoTask_shouldGiveTheClansANewHour_whenTheServerWasDownAtTheOldOne(int warLength, int minutes) {
            final long now = WorldLoopExtension.callInPass(ClockBridge::wallMillis);
            when(war.getTWStartTimeInMillis())
                    .thenReturn(now - Duration.ofMinutes(30).toMillis());
            when(war.getWarLength()).thenReturn(Duration.ofMinutes(warLength));

            restartsAfter(now - 60_000L);
            verify(fort)
                    .setSiegeDate(longThat(date ->
                            Math.abs(date - now - Duration.ofMinutes(minutes).toMillis()) < 5_000L));
            elapse(Duration.ofMinutes(minutes - 1));
            verify(counting, never()).startSiege();
            elapse(Duration.ofMinutes(2));

            verify(counting).startSiege();
        }

        @Test
        void checkAutoTask_shouldForgetTheClans_whenTheirSiegeHadBegun() {
            restartsAfter(0);
            elapse(Duration.ofMinutes(61));

            verify(counting, never()).startSiege();
            verify(fortSieges).deleteSiegeClans(FORT_ID);
        }

        @Test
        void removeAttacker_shouldBringTheMerchantBack_whenTheLastClanWithdraws() {
            WorldLoopExtension.runInPass(() -> counting.addAttacker(leader, false));
            elapse(Duration.ofMinutes(55));
            verify(fort).despawnSuspiciousMerchant();

            WorldLoopExtension.runInPass(() -> counting.removeAttacker(clan));

            verify(fort).spawnSuspiciousMerchant();
        }

        @Test
        void clearSiegeClan_shouldCallOffTheSiegeItsOwnerIsAloneToAttack() {
            final Fort owned = mock(Fort.class);
            when(owned.getSiegeDate()).thenReturn(Calendar.getInstance());
            when(owned.getOwnerClan()).thenReturn(clan);
            when(fortSieges.getSieges()).thenReturn(List.of(counting));

            WorldLoopExtension.runInPass(() -> {
                counting.addAttacker(leader, false);
                new FortSiege(owned).clearSiegeClan();
            });
            elapse(Duration.ofMinutes(61));

            verify(counting, never()).startSiege();
            verify(fortSieges).deleteSiegeClan(FORT_ID, CLAN_ID);
            verify(fort).setSiegeDate(0);
        }

        @ParameterizedTest(name = "{0} minutes before the siege")
        @CsvSource({"90", "45", "7", "3"})
        void checkAutoTask_shouldGoOnWithTheCountdown_afterARestart(int minutes) {
            final Calendar date = Calendar.getInstance();
            date.setTimeInMillis(WorldLoopExtension.callInPass(ClockBridge::wallMillis) + (minutes * 60_000L));
            when(fort.getSiegeDate()).thenReturn(date);
            when(fortSieges.findSiegeClanIds(FORT_ID)).thenReturn(List.of(CLAN_ID));

            WorldLoopExtension.runInPass(counting::checkAutoTask);
            elapse(Duration.ofMinutes(minutes).minusSeconds(1));
            verify(counting, never()).startSiege();
            elapse(Duration.ofSeconds(2));

            verify(counting).startSiege();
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
    class EndSiege {
        /** The date of the merchant saved without the end of the registrations would begin the siege again. */
        @Test
        void endSiege_shouldSaveTheDateWithTheEndOfTheRegistrations() {
            final UUID fortId = EntityIds.next();
            final UUID siegeId = AggregateIds.named(FortSiegeAggregate.TYPE, FORT_ID);
            when(fort.getPersistentId()).thenReturn(fortId);
            when(fort.getZone()).thenReturn(mock(SiegeZone.class));
            doAnswer(_ -> {
                        WorldPartition.writeBehind().join(siegeId);
                        return null;
                    })
                    .when(fortSieges)
                    .deleteSiegeClans(FORT_ID);

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                siege.inProgress = true;
                siege.endSiege();
                return List.of(
                        WorldPartition.writeBehind().isLinked(fortId),
                        WorldPartition.writeBehind().isLinked(siegeId));
            });

            assertThat(actual).containsExactly(true, true);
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

    @Nested
    class Course {
        private final SiegeZone zone = mock(SiegeZone.class);
        private final Player attacker = mock(Player.class);

        @BeforeEach
        void setUp() {
            final ClanTable clans = mock(ClanTable.class);
            bind(ClanTable.class, ClanTable::getInstance, clans);
            bind(EventDispatcher.class, EventDispatcher::getInstance, mock(EventDispatcher.class));
            final Clan clan = player.getClan();
            when(clans.getClan(CLAN_ID)).thenReturn(clan);
            when(fortSieges.saveSiegeClan(FORT_ID, CLAN_ID)).thenReturn(true);
            when(fortSieges.findSiegeClanIds(FORT_ID)).thenReturn(List.of(CLAN_ID));
            when(attacker.isOnline()).thenReturn(true);
            WorldTestObjects.place(attacker);
            when(attacker.changedState(any())).thenReturn(new ChangedState());
            when(clan.getOnlineMembers(anyInt())).thenReturn(List.of(attacker));
            when(attacker.getClan()).thenReturn(clan);
            when(zone.getPlayersInside()).thenReturn(ObjectLists.unmodifiable(ObjectArrayList.of(attacker)));
            final boolean[] inside = {true};
            when(zone.isCharacterInZone(any())).thenAnswer(_ -> inside[0]);
            doAnswer(_ -> inside[0] = false).when(attacker).teleToLocation(any(TeleportWhereType.class));
            when(fort.getZone()).thenReturn(zone);
            when(fort.getName()).thenReturn("fort");
            when(fort.getFlagPole()).thenReturn(mock(StaticObject.class));
            WorldLoopExtension.runInPass(() -> siege.addAttacker(player, false));
        }

        @Test
        void siege_shouldBeginAndEnd() {
            WorldLoopExtension.runInPass(siege::startSiege);
            verify(attacker).teleToLocation(TeleportWhereType.TOWN);
            verify(zone).setActive(true);

            WorldLoopExtension.runInPass(siege::endSiege);
            verify(zone).setActive(false);
            verify(zone).setSiegeInstance(null);
        }

        /** The client decides how long it loads, at most as long as the server waits for it. */
        @ParameterizedTest(name = "still under way: {0}")
        @ValueSource(booleans = {true, false})
        void siege_shouldSendAwayAnAttackerWhoArrivesInside_whileItIsUnderWay(boolean underWay) {
            when(fortSieges.getSiegeLength()).thenReturn(Duration.ofHours(1));
            final Player late = WorldTestObjects.player(268_439_403);
            final Clan clan = player.getClan();
            when(late.getClan()).thenReturn(clan);
            when(zone.isCharacterInZone(late)).thenReturn(false);
            when(late.isTeleporting()).thenReturn(true);
            WorldLoopExtension.runInPass(() -> World.setLoading(late, true));
            try {
                WorldLoopExtension.runInPass(siege::startSiege);
                verify(zone).setActive(true);
                if (!underWay) {
                    WorldLoopExtension.runInPass(siege::endSiege);
                }

                when(late.isTeleporting()).thenReturn(false);
                when(zone.isCharacterInZone(late)).thenReturn(true);
                WorldLoopExtension.runInPass(() -> LateLeavers.arrived(late));
            } finally {
                WorldLoopExtension.runInPass(() -> World.setLoading(late, false));
            }

            verify(late, underWay ? times(1) : never()).teleToLocation(TeleportWhereType.TOWN);
        }

        private FortSiege restart(Duration begunBefore) {
            when(fortSieges.getSiegeLength()).thenReturn(Duration.ofHours(1));
            when(fortSieges.getInterrupted(FORT_ID))
                    .thenReturn(InterruptedFortSiege.builder()
                            .course(FortSiegeCourse.builder()
                                    .fortId(FORT_ID)
                                    .beganAt(
                                            Instant.ofEpochMilli(WorldLoopExtension.callInPass(ClockBridge::wallMillis))
                                                    .minus(begunBefore))
                                    .build())
                            .ruins(List.of(FortSiegeRuin.builder()
                                    .id(new FortSiegeRuin.Key(FORT_ID, DOOR))
                                    .build()))
                            .headquarters(List.of())
                            .build());
            final FortSiege loaded = WorldLoopExtension.callInPass(() -> new FortSiege(fort));
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.passAfter(Duration.ofMillis(20));
            return loaded;
        }

        @Test
        void siege_shouldGoOnUntilItsUsualEnd_withItsFallenGateInRuins() {
            final Door fallen = mock(Door.class);
            when(fallen.getId()).thenReturn(DOOR);
            final Door whole = mock(Door.class);
            when(fort.getDoors()).thenReturn(List.of(fallen, whole));

            final FortSiege goesOn = restart(Duration.ofMinutes(50));

            assertThat(goesOn.inProgress).isTrue();
            verify(fortSieges).takeUpInterrupted(FORT_ID);
            verify(fallen).destroy();
            verify(whole, never()).destroy();
            WorldLoopExtension.passAfter(Duration.ofMinutes(9));
            assertThat(goesOn.inProgress).isTrue();
            WorldLoopExtension.passAfter(Duration.ofMinutes(1));
            assertThat(goesOn.inProgress).isFalse();
        }

        @Test
        void siege_shouldEndOnce_whenItsEndHasPassedMeanwhile() {
            final FortSiege over = restart(Duration.ofHours(2));

            assertThat(over.inProgress).isFalse();
            verify(fortSieges).takeUpInterrupted(FORT_ID);
            verify(fortSieges).deleteSiegeClans(FORT_ID);
            verify(zone, never()).setActive(true);
        }

        @Test
        void siege_shouldEnd_whenItsAttackersAreDissolvedMeanwhile() {
            when(fortSieges.findSiegeClanIds(FORT_ID)).thenReturn(List.of());

            final FortSiege over = restart(Duration.ofMinutes(5));

            assertThat(over.inProgress).isFalse();
            verify(fortSieges).takeUpInterrupted(FORT_ID);
            verify(zone, never()).setActive(true);
        }

        /** The clan is registered here too, but fights in the siege of a castle at that moment. */
        @Test
        void startSiege_shouldLeaveAnAttackerWhereItIs_whenItFightsInAnotherSiege() {
            when(zone.isCharacterInZone(any())).thenReturn(false);

            WorldLoopExtension.runInPass(siege::startSiege);

            verify(attacker, never()).teleToLocation(any(TeleportWhereType.class));
            verify(zone).setActive(true);
        }

        @Test
        void siege_shouldEndAfterItHasBegun_whenItIsStoppedBeforeTheAttackersAreOut() {
            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    siege.startSiege();
                    siege.endSiege();
                });
                verify(zone, never()).setActive(anyBoolean());

                others.end();
            }

            assertThat(WorldLoopExtension.callInPass(siege::isInProgress)).isFalse();
            final InOrder order = inOrder(attacker, zone);
            order.verify(attacker).teleToLocation(TeleportWhereType.TOWN);
            order.verify(zone).setActive(true);
            order.verify(zone).setActive(false);
        }
    }
}
