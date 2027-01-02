/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.combat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.combat.view.DeathShown;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCTeam;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.minigame.UndergroundColiseum;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerevent.EventPlayers;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RestartPointsTest {
    private static final Location TOWN = new Location(1, 2, 3);
    private static final Location FLAG = new Location(4, 5, 6);
    private static final Location HOME = new Location(7, 8, 9);

    private final Player player = WorldTestObjects.player(1);
    private final ClientPort port = mock(ClientPort.class);
    private final Clan clan = mock(Clan.class);
    private final Siege siege = mock(Siege.class);
    private final SiegeClan attacker = mock(SiegeClan.class);
    private final Npc flag = mock(Npc.class);
    private final MapRegionData regions = mock(MapRegionData.class);
    private final CastleManager castles = mock(CastleManager.class);
    private final TerritoryWarManager territories = mock(TerritoryWarManager.class);
    private final CHSiegeManager halls = mock(CHSiegeManager.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final PlayerStat stat = mock(PlayerStat.class);

    @BeforeEach
    void aDeadPlayer() {
        when(player.getPort()).thenReturn(port);
        when(player.isDead()).thenReturn(true);
        when(player.getAccessLevel()).thenReturn(mock(AccessLevel.class));
        when(player.getInventory()).thenReturn(inventory);
        when(regions.getTeleToLocation(player, TeleportWhereType.TOWN)).thenReturn(TOWN);
        when(flag.getLocation()).thenReturn(FLAG);
    }

    @Nested
    class Offer {
        @Test
        void offer_shouldHoldNoCastle_whenTheClanHasNone() {
            when(player.getClan()).thenReturn(clan);

            assertThat(offered()).containsExactly(RestartPoint.TOWN);
        }

        @Test
        void offer_shouldHoldEveryPlaceOfTheClan() {
            when(player.getClan()).thenReturn(clan);
            when(clan.getHideoutId()).thenReturn(1);
            when(clan.getCastleId()).thenReturn(1);
            when(clan.getFortId()).thenReturn(1);

            assertThat(offered())
                    .containsExactlyInAnyOrder(
                            RestartPoint.TOWN, RestartPoint.CLAN_HALL, RestartPoint.CASTLE, RestartPoint.FORTRESS);
        }

        @Test
        void offer_shouldHoldTheFlag_whenTheClanAttacksTheCastleWithOne() {
            attackTheCastle(0);

            assertThat(offered()).containsExactlyInAnyOrder(RestartPoint.TOWN, RestartPoint.SIEGE_HQ);
        }

        @Test
        void offer_shouldHoldTheHeadquartersOfATerritoryWar_unlessThePlayerFlies() {
            headquartersInTheTerritoryWar();

            assertThat(offered()).contains(RestartPoint.SIEGE_HQ);
            when(player.isFlyingMounted()).thenReturn(true);
            assertThat(offered()).doesNotContain(RestartPoint.SIEGE_HQ);
        }

        @Test
        void offer_shouldHoldTheFlagOfAClanHallSiege_whileItIsOn() {
            final SiegableHall hall = mock(SiegableHall.class);
            final ClanHallSiege<?> hallSiege = mock(ClanHallSiege.class);
            when(player.getClan()).thenReturn(clan);
            when(halls.getNearbyClanHall(player)).thenReturn(hall);
            doReturn(hallSiege).when(hall).getSiege();
            when(hallSiege.checkIsAttacker(clan)).thenReturn(true);
            when(hall.isInSiege()).thenReturn(true);
            assertThat(offered()).doesNotContain(RestartPoint.SIEGE_HQ);

            when(hallSiege.getAttackerClan(clan)).thenReturn(attacker);
            when(attacker.getFirstFlag()).thenReturn(flag);
            assertThat(offered()).contains(RestartPoint.SIEGE_HQ);

            // A clan is registered for weeks before the siege begins.
            when(hall.isInSiege()).thenReturn(false);
            assertThat(offered()).doesNotContain(RestartPoint.SIEGE_HQ);
        }

        @Test
        void offer_shouldHoldRevivalInPlace_onlyWhenAGameMasterHasTheRight() {
            when(player.isGM()).thenReturn(true);
            assertThat(offered()).doesNotContain(RestartPoint.IN_PLACE);

            when(player.getAccessLevel().allowFixedRes()).thenReturn(true);
            assertThat(offered()).contains(RestartPoint.IN_PLACE);
        }

        @Test
        void offer_shouldHoldOnlyTheItem_whenThePlayerIsAlreadyBeingRaised() {
            when(player.isDead()).thenReturn(true);
            WorldLoopExtension.runInPass(() -> PendingRevivals.begin(player));
            when(inventory.haveItemForSelfResurrection()).thenReturn(true);

            assertThat(offered()).containsExactly(RestartPoint.IN_PLACE);
        }

        private Set<RestartPoint> offered() {
            final Set<RestartPoint> points = EnumSet.noneOf(RestartPoint.class);
            inTheWorld(() -> points.addAll(RestartPoints.offer(player).restartPoints()));
            return points;
        }
    }

    @Nested
    class Choose {
        @Test
        void choose_shouldBringThePlayerToTown() {
            inTheWorld(() -> {
                RestartPoints.offer(player);
                RestartPoints.choose(player, RestartPoint.TOWN);
            });

            verify(player).teleToLocation(TOWN, true);
        }

        @Test
        void choose_shouldLeaveThePlayerThere_whenThePointWasNotOffered() {
            when(player.getClan()).thenReturn(clan);

            inTheWorld(() -> {
                RestartPoints.offer(player);
                when(clan.getCastleId()).thenReturn(1);
                RestartPoints.choose(player, RestartPoint.CASTLE);
            });

            verify(player, never()).teleToLocation(any(Location.class), anyBoolean());
            verify(port).emit(any(DeathShown.class));
        }

        @Test
        void choose_shouldLetThePlayerChooseAgain_whenTheFlagIsGone() {
            attackTheCastle(0);

            inTheWorld(() -> {
                RestartPoints.offer(player);
                when(attacker.getFirstFlag()).thenReturn(null);
                RestartPoints.choose(player, RestartPoint.SIEGE_HQ);
            });
            inTheWorldAfter(Duration.ofMillis(1));
            verify(player, never()).teleToLocation(any(Location.class), anyBoolean());
            verify(port).emit(new DeathShown(1, Set.of(RestartPoint.TOWN), false));

            inTheWorld(() -> RestartPoints.choose(player, RestartPoint.TOWN));
            inTheWorldAfter(Duration.ofMillis(1));
            verify(player).teleToLocation(TOWN, true);
        }

        @ParameterizedTest
        @CsvSource({"CLAN_HALL, CLANHALL", "CASTLE, CASTLE", "FORTRESS, FORTRESS"})
        void choose_shouldBringThePlayerToThePlaceOfItsClan(RestartPoint point, TeleportWhereType where) {
            when(player.getClan()).thenReturn(clan);
            when(clan.getHideoutId()).thenReturn(1);
            when(clan.getCastleId()).thenReturn(1);
            when(clan.getFortId()).thenReturn(1);
            when(regions.getTeleToLocation(player, where)).thenReturn(HOME);

            offerAndChoose(point);

            verify(player).teleToLocation(HOME, true);
        }

        @Test
        void choose_shouldBringTheOwnerOfACastleHome_whenItDiesNearASiegeOfOthers() {
            attackTheCastle(0);
            when(siege.checkIsAttacker(clan)).thenReturn(false);
            when(siege.getAttackerClan(clan)).thenReturn(null);
            ownACastleThatRestoresExp();

            offerAndChoose(RestartPoint.CASTLE);

            verify(player).teleToLocation(HOME, true);
            verify(stat).addExp(100);
        }

        @Test
        void choose_shouldBringAnAttackerWithACastleToTown_withoutItsExp() {
            attackTheCastle(0);
            ownACastleThatRestoresExp();

            offerAndChoose(RestartPoint.CASTLE);
            inTheWorldAfter(Duration.ofMillis(1));

            verify(player).teleToLocation(TOWN, true);
            verify(stat, never()).addExp(anyLong());
        }

        @Test
        void choose_shouldBringThePlayerToTheHeadquartersOfATerritoryWar() {
            headquartersInTheTerritoryWar();

            offerAndChoose(RestartPoint.SIEGE_HQ);

            verify(player).teleToLocation(FLAG, true);
        }

        @Test
        void choose_shouldPreferTheFlagOfTheSiege_whenTheClanHasTheHeadquartersOfATerritoryWarToo() {
            headquartersInTheTerritoryWar();
            when(territories.getHQForClan(clan).getLocation()).thenReturn(HOME);
            attackTheCastle(0);

            offerAndChoose(RestartPoint.SIEGE_HQ);
            inTheWorldAfter(Duration.ofMillis(1));

            verify(player).teleToLocation(FLAG, true);
        }

        @Test
        void choose_shouldRaiseAParticipantOfTheFestivalWhereItLies_withoutAnItem() {
            when(player.isFestivalParticipant()).thenReturn(true);
            when(player.getInstanceId()).thenReturn(7);
            when(inventory.haveItemForSelfResurrection()).thenReturn(true);

            offerAndChoose(RestartPoint.TOWN);

            verify(player).setInstanceId(7);
            verify(player).teleToLocation(any(Location.class), eq(true));
            verify(player, never()).teleToLocation(TOWN, true);
        }

        @Test
        void choose_shouldBringAPrisonerToJail_whateverItChooses() {
            when(player.isJailed()).thenReturn(true);

            offerAndChoose(RestartPoint.CASTLE);

            verify(player).teleToLocation(new Location(-114356, -249645, -2984), true);
        }

        @Test
        void choose_shouldLeaveAFighterOfTheUndergroundColiseumThere() {
            inTheWorld(() -> UndergroundColiseum.enterPoint(player, mock(UCTeam.class)));

            offerAndChoose(RestartPoint.TOWN);

            verify(player, never()).teleToLocation(any(Location.class), anyBoolean());
        }

        @Test
        void choose_shouldTellAnAttackerAtOnce_whenItMayNotGoThere() {
            attackTheCastle(30_000);

            offerAndChoose(RestartPoint.CLAN_HALL);

            verify(port).emit(any(DeathShown.class));
        }

        @Test
        void choose_shouldBringAnAttackerToItsFlagOnlyAfterTheDelayOfTheSiege() {
            attackTheCastle(30_000);

            inTheWorld(() -> {
                RestartPoints.offer(player);
                RestartPoints.choose(player, RestartPoint.SIEGE_HQ);
            });
            verify(player, never()).teleToLocation(any(Location.class), anyBoolean());

            inTheWorldAfter(Duration.ofSeconds(30));
            verify(player).teleToLocation(FLAG, true);
        }

        @Test
        void choose_shouldWaitOnceAndTakeTheLastChoice_whenAnAttackerChoosesAHundredTimes() {
            attackTheCastle(30_000);

            inTheWorld(() -> {
                RestartPoints.offer(player);
                for (int i = 0; i < 99; i++) {
                    RestartPoints.choose(player, RestartPoint.TOWN);
                }
            });
            inTheWorldAfter(Duration.ofSeconds(20));
            inTheWorld(() -> RestartPoints.choose(player, RestartPoint.SIEGE_HQ));
            inTheWorldAfter(Duration.ofSeconds(10));

            verify(player).teleToLocation(FLAG, true);
            verify(player, never()).teleToLocation(TOWN, true);
            verify(player).tell(any(ServerTextShown.class));
        }

        @Test
        void choose_shouldBeginTheDelayAnew_whenAnAttackerDiesAgain() {
            attackTheCastle(30_000);

            offerAndChoose(RestartPoint.SIEGE_HQ);
            inTheWorldAfter(Duration.ofSeconds(20));
            offerAndChoose(RestartPoint.SIEGE_HQ);
            inTheWorldAfter(Duration.ofSeconds(20));
            verify(player, never()).teleToLocation(any(Location.class), anyBoolean());

            inTheWorldAfter(Duration.ofSeconds(10));
            verify(player).teleToLocation(FLAG, true);
        }

        @Test
        void choose_shouldLeaveAnAttackerThere_whenAHealerWasFaster() {
            attackTheCastle(30_000);

            inTheWorld(() -> {
                RestartPoints.offer(player);
                RestartPoints.choose(player, RestartPoint.SIEGE_HQ);
            });
            when(player.isDead()).thenReturn(false);

            inTheWorldAfter(Duration.ofSeconds(30));
            verify(player, never()).teleToLocation(any(Location.class), anyBoolean());
        }

        /** The match counts who is still alive, so a fallen fighter must not rise before it has done so. */
        @Test
        void choose_shouldLeaveAFighterOfTheOlympiadThere() {
            WorldLoopExtension.runInPass(() -> OlympiadMatches.enterArena(player, 1, 1, 0));

            inTheWorld(() -> {
                RestartPoints.offer(player);
                RestartPoints.choose(player, RestartPoint.TOWN);
            });

            verify(player, never()).teleToLocation(any(Location.class), anyBoolean());
        }

        @ParameterizedTest
        @EnumSource(RestartPoint.class)
        void choose_shouldLetTheEventRaiseThePlayer_whicheverPointItIs(RestartPoint point) {
            final List<String> raised = new ArrayList<>();
            WorldLoopExtension.runInPass(() -> {
                EventPlayers.enter(player);
                EventPlayers.raiseBy(player, () -> raised.add("raised"));
            });

            offerAndChoose(point);
            assertThat(raised).hasSize(1);
            verify(player, never()).teleToLocation(any(Location.class), anyBoolean());

            WorldLoopExtension.runInPass(() -> {
                EventPlayers.leave(player);
                EventPlayers.enter(player);
            });
            offerAndChoose(RestartPoint.TOWN);
            assertThat(raised).as("the next event raises nobody").hasSize(1);
            verify(player).teleToLocation(TOWN, true);
        }

        @Test
        void choose_shouldBringThePlayerToTown_whenItsEventRaisesNobody() {
            WorldLoopExtension.runInPass(() -> EventPlayers.enter(player));

            offerAndChoose(RestartPoint.TOWN);

            verify(player).teleToLocation(TOWN, true);
        }

        @Test
        void choose_shouldReviveInPlace_forAnItem() {
            when(inventory.haveItemForSelfResurrection()).thenReturn(true);

            inTheWorld(() -> {
                try (MockedStatic<ItemTransfers> items = mockStatic(ItemTransfers.class)) {
                    RestartPoints.offer(player);
                    items.when(() -> ItemTransfers.take(any(), eq(player), eq(13_300), anyLong(), any()))
                            .thenReturn(true);
                    RestartPoints.choose(player, RestartPoint.IN_PLACE);
                }
            });

            verify(player).doRevive(100);
            verify(player, never()).teleToLocation(any(Location.class), anyBoolean());
        }

        @Test
        void choose_shouldDoNothing_whenThePlayerIsOnItsWayAlready() {
            inTheWorld(() -> {
                RestartPoints.offer(player);
                when(player.isTeleporting()).thenReturn(true);
                RestartPoints.choose(player, RestartPoint.TOWN);
            });

            verify(player, never()).teleToLocation(any(Location.class), anyBoolean());
            verify(port, never()).emit(any());
        }
    }

    @Nested
    class Arrive {
        @Test
        void arrive_shouldOfferTheWayBackAgain_whenTheServerHasMovedTheDead() {
            inTheWorld(() -> RestartPoints.arrive(player));

            verify(port).emit(new DeathShown(1, Set.of(RestartPoint.TOWN), false));
        }

        @Test
        void arrive_shouldRaiseThePlayer_whenItWasResurrectedOnTheWay() {
            when(player.isDead()).thenReturn(true);
            WorldLoopExtension.runInPass(() -> PendingRevivals.begin(player));

            inTheWorld(() -> RestartPoints.arrive(player));

            verify(player).doRevive();
        }

        @Test
        void arrive_shouldDoNothing_whenThePlayerIsAlive() {
            when(player.isDead()).thenReturn(false);

            inTheWorld(() -> RestartPoints.arrive(player));

            verify(port, never()).emit(any());
            verify(player, never()).doRevive();
        }
    }

    private void offerAndChoose(RestartPoint point) {
        inTheWorld(() -> {
            RestartPoints.offer(player);
            RestartPoints.choose(player, point);
        });
    }

    private void headquartersInTheTerritoryWar() {
        final SiegeFlag headquarters = mock(SiegeFlag.class);
        when(headquarters.getLocation()).thenReturn(FLAG);
        when(player.getClan()).thenReturn(clan);
        when(territories.getHQForClan(clan)).thenReturn(headquarters);
    }

    private void ownACastleThatRestoresExp() {
        final Castle own = mock(Castle.class);
        final Castle.CastleFunction restoresExp = mock(Castle.CastleFunction.class);
        when(restoresExp.getLevel()).thenReturn(50);
        when(own.getFunction(Castle.FUNC_RESTORE_EXP)).thenReturn(restoresExp);
        when(clan.getCastleId()).thenReturn(1);
        when(castles.getCastleByOwner(clan)).thenReturn(own);
        when(regions.getTeleToLocation(player, TeleportWhereType.CASTLE)).thenReturn(HOME);
        when(player.getStat()).thenReturn(stat);
        inTheWorld(() -> LostExp.load(player, 200));
    }

    private void attackTheCastle(int respawnDelay) {
        final Castle castle = mock(Castle.class);
        when(castles.getCastle(player)).thenReturn(castle);
        when(castle.getSiege()).thenReturn(siege);
        when(siege.isInProgress()).thenReturn(true);
        when(siege.checkIsAttacker(clan)).thenReturn(true);
        when(siege.getAttackerClan(clan)).thenReturn(attacker);
        when(siege.getAttackerRespawnDelay()).thenReturn(Duration.ofMillis(respawnDelay));
        when(attacker.getFirstFlag()).thenReturn(flag);
        when(player.getClan()).thenReturn(clan);
    }

    private void inTheWorld(Runnable work) {
        withManagers(() -> WorldLoopExtension.runInPass(work));
    }

    private void inTheWorldAfter(Duration time) {
        withManagers(() -> WorldLoopExtension.passAfter(time));
    }

    private void withManagers(Runnable work) {
        try (MockedStatic<MapRegionData> regionData = mockStatic(MapRegionData.class);
                MockedStatic<CastleManager> castleManager = mockStatic(CastleManager.class);
                MockedStatic<FortManager> forts = mockStatic(FortManager.class);
                MockedStatic<CHSiegeManager> hallManager = mockStatic(CHSiegeManager.class);
                MockedStatic<TerritoryWarManager> territoryManager = mockStatic(TerritoryWarManager.class);
                MockedStatic<ClanHallTable> clanHalls = mockStatic(ClanHallTable.class);
                MockedStatic<OlympiadManager> olympiad = mockStatic(OlympiadManager.class)) {
            regionData.when(MapRegionData::getInstance).thenReturn(regions);
            castleManager.when(CastleManager::getInstance).thenReturn(castles);
            forts.when(FortManager::getInstance).thenReturn(mock(FortManager.class));
            hallManager.when(CHSiegeManager::getInstance).thenReturn(halls);
            territoryManager.when(TerritoryWarManager::getInstance).thenReturn(territories);
            clanHalls.when(ClanHallTable::getInstance).thenReturn(mock(ClanHallTable.class));
            olympiad.when(OlympiadManager::getInstance).thenReturn(mock(OlympiadManager.class));
            work.run();
        }
    }
}
