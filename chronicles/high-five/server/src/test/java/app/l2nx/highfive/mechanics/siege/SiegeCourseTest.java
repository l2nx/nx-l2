/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SiegeScheduleData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.managers.CastleSiegeAggregate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldFact;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.repository.siege.model.CastleSiege;
import app.l2nx.highfive.repository.siege.model.CastleSiegeRuin;
import app.l2nx.highfive.repository.siege.model.CastleSiegeRuin.Structure;
import app.l2nx.highfive.siege.CastleSiegeBegan;
import app.l2nx.highfive.siege.CastleSiegeEnded;
import app.l2nx.highfive.siege.MercTicketManager;
import app.l2nx.highfive.siege.SiegeManager;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.siege.repository.CastleMercenary;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

/** A castle siege with the owner of the castle, an observer and a stranger inside its zone from the start to the end. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class SiegeCourseTest {
    private static final int CASTLE_ID = 3;
    private static final int OWNER = 268_435_456;
    private static final int ATTACKER = 268_435_457;

    private final Castle castle = mock(Castle.class);
    private final SiegeZone zone = mock(SiegeZone.class);
    private final SiegeManager sieges = mock(SiegeManager.class);
    private final MercTicketManager mercenaries = mock(MercTicketManager.class);
    private Spawn guardSpawn;
    private MockedConstruction<Spawn> spawns;
    private final Npc guard = mock(Npc.class);
    private final Player owner = mock(Player.class);
    private final Player observer = mock(Player.class);
    private final Player stranger = mock(Player.class);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private final Set<Player> inside = new HashSet<>();
    private Siege siege;

    @BeforeEach
    void loadSiege() {
        bind(SiegeScheduleData.class, SiegeScheduleData::getInstance, mock(SiegeScheduleData.class));
        bind(SiegeManager.class, SiegeManager::getInstance, sieges);
        bind(MercTicketManager.class, MercTicketManager::getInstance, mercenaries);
        bind(EventDispatcher.class, EventDispatcher::getInstance, mock(EventDispatcher.class));
        final ClanTable clans = mock(ClanTable.class);
        bind(ClanTable.class, ClanTable::getInstance, clans);
        bridges.add(mockStatic(World.class));
        when(clans.getClan(anyInt())).thenAnswer(call -> {
            final Clan clan = mock(Clan.class);
            when(clan.getId()).thenReturn(call.getArgument(0));
            when(clan.getName()).thenReturn("clan");
            when(clan.getOnlineMembers(anyInt())).thenReturn(List.of());
            return clan;
        });
        when(castle.getResidenceId()).thenReturn(CASTLE_ID);
        when(castle.getPersistentId()).thenReturn(EntityIds.next());
        when(castle.getName()).thenReturn("castle");
        when(castle.getOwnerId()).thenReturn(OWNER);
        when(castle.getZone()).thenReturn(zone);
        when(castle.getSiegeDate()).thenReturn(Calendar.getInstance());
        when(sieges.getSiegeClans(CASTLE_ID)).thenReturn(Map.of(ATTACKER, SiegeClanType.ATTACKER));
        when(owner.getClanId()).thenReturn(OWNER);
        final Clan ownerClan = mock(Clan.class);
        when(ownerClan.getId()).thenReturn(OWNER);
        when(owner.getClan()).thenReturn(ownerClan);
        for (Player player : List.of(owner, observer, stranger)) {
            when(player.isOnline()).thenReturn(true);
            WorldTestObjects.place(player);
        }
        inside.addAll(List.of(owner, observer, stranger));
        when(zone.isCharacterInZone(any())).thenAnswer(call -> inside.contains(call.<Player>getArgument(0)));
        doAnswer(call -> inside.remove(stranger)).when(stranger).teleToLocation(any(TeleportWhereType.class));
        WorldLoopExtension.runInPass(() -> Observers.begin(observer));
        when(zone.getPlayersInside())
                .thenReturn(ObjectLists.unmodifiable(ObjectArrayList.of(owner, observer, stranger)));
        when(mercenaries.getMaxAllowedMerc(CASTLE_ID)).thenReturn(1);
        when(mercenaries.findMercenaries(CASTLE_ID))
                .thenReturn(List.of(CastleMercenary.builder()
                        .id(EntityIds.next())
                        .castleId(CASTLE_ID)
                        .npcId(35_010)
                        .build()));
        spawns = mockConstruction(Spawn.class, (spawn, _) -> {
            when(spawn.getLastSpawn()).thenReturn(guard);
            guardSpawn = spawn;
        });
        siege = WorldLoopExtension.callInPass(() -> {
            final Siege loaded = new Siege(castle);
            loaded.startAutoTask();
            return loaded;
        });
    }

    @AfterEach
    void releaseBridges() {
        WorldLoopExtension.runInPass(() -> SiegeSides.ended(CASTLE_ID));
        bridges.forEach(MockedStatic::close);
        spawns.close();
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    @Test
    void startSiege_shouldBegin_whenTheOwnerIsInTheZone() {
        WorldLoopExtension.runInPass(siege::startSiege);

        assertThat(siege.inProgress).isTrue();
        verify(zone).setActive(true);
        verify(guardSpawn).init();
        verifyOnlyTheStrangerWasSentAway(1);
    }

    @Nested
    class AmongOtherCrowds {
        private BusyMassWork others;

        @BeforeEach
        void takeTheShare() {
            others = new BusyMassWork();
        }

        @AfterEach
        void giveItBack() {
            others.close();
        }

        @Test
        void startSiege_shouldWaitUntilTheLastEnemyIsOut() {
            WorldLoopExtension.runInPass(siege::startSiege);
            verify(stranger, never()).teleToLocation(any(TeleportWhereType.class));
            verify(zone, never()).setActive(true);

            others.end();

            final InOrder order = inOrder(stranger, zone);
            order.verify(stranger).teleToLocation(TeleportWhereType.TOWN);
            order.verify(zone).setActive(true);
            verify(guardSpawn).init();
            verifyOnlyTheStrangerWasSentAway(1);
        }

        @Test
        void startSiege_shouldBegin_whenTheEnemyLeavesTheGameMeanwhile() {
            WorldLoopExtension.runInPass(siege::startSiege);
            when(stranger.isOnline()).thenReturn(false);

            others.end();

            verify(stranger, never()).teleToLocation(any(TeleportWhereType.class));
            verify(zone).setActive(true);
        }

        /** A client loads the town for seconds, and the zone counts the player until it arrives. */
        @Test
        void startSiege_shouldSendAwayOnce_whoIsStillOnItsWay() {
            doAnswer(_ -> {
                        when(stranger.isTeleporting()).thenReturn(true);
                        return null;
                    })
                    .when(stranger)
                    .teleToLocation(any(TeleportWhereType.class));
            WorldLoopExtension.runInPass(siege::startSiege);

            others.end();

            verifyOnlyTheStrangerWasSentAway(1);
            verify(zone).setActive(true);
        }

        @Test
        void startSiege_shouldSendAwayWhoDiesMeanwhile() {
            WorldLoopExtension.runInPass(siege::startSiege);
            when(stranger.isDead()).thenReturn(true);

            others.end();

            verifyOnlyTheStrangerWasSentAway(1);
        }

        @Test
        void endSiege_shouldLeaveNothingOfTheSiege_whenAGmStopsItBeforeTheLastEnemyIsOut() {
            WorldLoopExtension.runInPass(() -> {
                siege.startSiege();
                siege.endSiege();
                siege.endSiege();
            });

            others.end();

            assertThat(siege.inProgress).isFalse();
            verify(castle).updateClansReputation(OWNER);
            final InOrder order = inOrder(zone);
            order.verify(zone).setActive(true);
            order.verify(zone).setActive(false);
            verify(guard).deleteMe();
        }

        @Test
        void endSiege_shouldTellOfTheBeginFirst_whenAGmStopsItBeforeTheLastEnemyIsOut() {
            final List<WorldFact> told = listenToTheWorld();
            WorldLoopExtension.runInPass(() -> {
                siege.startSiege();
                siege.endSiege();
            });
            assertThat(told).isEmpty();

            others.end();

            assertThat(told).containsExactly(new CastleSiegeBegan(CASTLE_ID), new CastleSiegeEnded(CASTLE_ID));
        }

        @Test
        void startSiege_shouldBeginAgain_afterASiegeThatEndedInPortions() {
            WorldLoopExtension.runInPass(siege::startSiege);
            others.end();
            WorldLoopExtension.runInPass(siege::endSiege);
            others.end();

            WorldLoopExtension.runInPass(() -> {
                siege.startAutoTask();
                siege.startSiege();
            });
            others.end();

            assertThat(siege.inProgress).isTrue();
            verify(zone, times(2)).setActive(true);
        }
    }

    @Test
    void endSiege_shouldLeaveNothingOfTheSiege_whenTheOwnerIsInTheZone() {
        WorldLoopExtension.runInPass(siege::startSiege);
        inside.add(stranger);

        WorldLoopExtension.runInPass(siege::endSiege);

        assertThat(siege.inProgress).isFalse();
        assertThat(WorldLoopExtension.callInPass(() -> List.of(
                        siege.getAttackerClans().size(),
                        siege.getDefenderClans().size())))
                .containsExactly(0, 0);
        verify(castle).updateClansReputation(OWNER);
        verify(sieges).deleteSiegeClans(CASTLE_ID, OWNER);
        verify(guardSpawn, times(2)).stopRespawn();
        verify(guard).deleteMe();
        verify(mercenaries).deleteMercenaries(CASTLE_ID);
        verify(zone).setActive(false);
        verify(zone).setSiegeInstance(null);
        verifyOnlyTheStrangerWasSentAway(2);
    }

    @Test
    void siege_shouldTellTheWorld_onceOfItsBeginAndOnceOfItsEnd() {
        final List<WorldFact> told = listenToTheWorld();

        WorldLoopExtension.runInPass(siege::startSiege);
        assertThat(told).containsExactly(new CastleSiegeBegan(CASTLE_ID));

        WorldLoopExtension.runInPass(siege::endSiege);
        assertThat(told).containsExactly(new CastleSiegeBegan(CASTLE_ID), new CastleSiegeEnded(CASTLE_ID));
    }

    private List<WorldFact> listenToTheWorld() {
        final List<WorldFact> told = new ArrayList<>();
        final MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class);
        events.when(() -> DomainEvents.publish(any(WorldFact.class))).thenAnswer(call -> told.add(call.getArgument(0)));
        bridges.add(events);
        return told;
    }

    @Test
    void startSiege_shouldBeginAgain_afterASiegeHasEnded() {
        WorldLoopExtension.runInPass(() -> {
            siege.startSiege();
            siege.endSiege();
            siege.startAutoTask();
            siege.startSiege();
        });

        assertThat(siege.inProgress).isTrue();
        verify(zone, times(2)).setActive(true);
    }

    @Test
    void midVictory_shouldSaveTheSiegeTogetherWithTheCastle() {
        bridges.add(mockStatic(RelationUpdates.class));
        WorldLoopExtension.runInPass(siege::startSiege);
        when(castle.getOwnerId()).thenReturn(ATTACKER);

        final List<Boolean> linked = WorldLoopExtension.callInPass(() -> {
            siege.midVictory();
            return List.of(
                    WorldPartition.writeBehind().isLinked(castle.getPersistentId()),
                    WorldPartition.writeBehind().isLinked(AggregateIds.named(CastleSiegeAggregate.TYPE, CASTLE_ID)));
        });

        assertThat(linked).containsExactly(true, true);
        verify(castle).removeUpgrade();
    }

    @Test
    void midVictory_shouldLeaveNoRuinsToTheNewOwner_beforeTheGatesStandAgain() {
        bridges.add(mockStatic(RelationUpdates.class));
        final Door gate = mock(Door.class);
        when(gate.isDead()).thenReturn(true);
        when(castle.getDoors()).thenReturn(List.of(gate));
        WorldLoopExtension.runInPass(siege::startSiege);
        assertThat(WorldLoopExtension.callInPass(siege::ruinRows)).hasSize(1);
        when(castle.getOwnerId()).thenReturn(ATTACKER);

        try (BusyMassWork others = new BusyMassWork()) {
            WorldLoopExtension.runInPass(siege::midVictory);

            assertThat(WorldLoopExtension.callInPass(siege::ruinRows)).isEmpty();
            others.end();
        }

        verify(castle).spawnDoor(true);
        assertThat(WorldLoopExtension.callInPass(siege::ruinRows)).hasSize(1);
    }

    /** The clan that has lost the castle is an attacker from now on. */
    @Test
    void midVictory_shouldSendTheAttackersToTheirFlag_andWhoTakesNoPartToTown() {
        bridges.add(mockStatic(RelationUpdates.class));
        final int otherAttacker = ATTACKER + 1;
        final Player attacker = mock(Player.class);
        WorldTestObjects.place(attacker);
        when(attacker.isOnline()).thenReturn(true);
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(otherAttacker);
        when(clan.getOnlineMembers(anyInt())).thenReturn(List.of(attacker));
        when(attacker.getClan()).thenReturn(clan);
        when(sieges.getSiegeClans(CASTLE_ID))
                .thenReturn(Map.of(ATTACKER, SiegeClanType.ATTACKER, otherAttacker, SiegeClanType.ATTACKER));
        WorldLoopExtension.runInPass(() -> {
            when(ClanTable.getInstance().getClan(otherAttacker)).thenReturn(clan);
            siege.startSiege();
        });
        inside.addAll(List.of(attacker, stranger));
        when(zone.getPlayersInside())
                .thenReturn(ObjectLists.unmodifiable(ObjectArrayList.of(owner, observer, attacker, stranger)));
        clearInvocations(stranger);
        when(castle.getOwnerId()).thenReturn(ATTACKER);

        WorldLoopExtension.runInPass(siege::midVictory);

        verify(attacker).teleToLocation(TeleportWhereType.SIEGEFLAG);
        verify(stranger).teleToLocation(TeleportWhereType.TOWN);
        verify(attacker, never()).teleToLocation(TeleportWhereType.TOWN);
        verify(owner).teleToLocation(TeleportWhereType.SIEGEFLAG);
        verify(observer, never()).teleToLocation(any(TeleportWhereType.class));
    }

    private enum Meanwhile {
        /** Its clan may be dissolved as well. */
        LEFT_ITS_CLAN(null),
        JOINED_THE_NEW_OWNER(ATTACKER),
        NOTHING(ATTACKER + 1);

        private final Integer clanId;

        Meanwhile(Integer clanId) {
            this.clanId = clanId;
        }
    }

    /** An attacker among many waits for its turn. */
    @ParameterizedTest
    @EnumSource(Meanwhile.class)
    void midVictory_shouldSendAnAttackerWhereItBelongs_whenItsTurnComes(Meanwhile meanwhile) {
        bridges.add(mockStatic(RelationUpdates.class));
        final Player attacker = mock(Player.class);
        WorldTestObjects.place(attacker);
        when(attacker.isOnline()).thenReturn(true);
        final Clan clan = clan(ATTACKER + 1);
        when(attacker.getClan()).thenReturn(clan);
        when(sieges.getSiegeClans(CASTLE_ID))
                .thenReturn(Map.of(ATTACKER, SiegeClanType.ATTACKER, ATTACKER + 1, SiegeClanType.ATTACKER));
        WorldLoopExtension.runInPass(siege::startSiege);
        inside.add(attacker);
        when(zone.getPlayersInside()).thenReturn(ObjectLists.unmodifiable(ObjectArrayList.of(attacker)));
        when(castle.getOwnerId()).thenReturn(ATTACKER);
        final Clan clanOfNow = meanwhile.clanId == null ? null : clan(meanwhile.clanId);

        try (BusyMassWork others = new BusyMassWork()) {
            WorldLoopExtension.runInPass(siege::midVictory);
            verify(attacker, never()).teleToLocation(any(TeleportWhereType.class));
            when(attacker.getClan()).thenReturn(clanOfNow);
            others.end();
        }

        verify(attacker, times(meanwhile == Meanwhile.NOTHING ? 1 : 0)).teleToLocation(TeleportWhereType.SIEGEFLAG);
        verify(attacker, times(meanwhile == Meanwhile.LEFT_ITS_CLAN ? 1 : 0)).teleToLocation(TeleportWhereType.TOWN);
    }

    private static Clan clan(int id) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(id);
        return clan;
    }

    @Test
    void removeDissolvedClan_shouldTakeItsFlags() {
        final Npc flag = mock(Npc.class);

        WorldLoopExtension.runInPass(() -> {
            siege.startSiege();
            siege.getAttackerClan(ATTACKER).addFlag(flag);
            siege.removeDissolvedClan(ATTACKER);
        });

        verify(flag).decayMe();
    }

    @Nested
    class AfterARestart {
        private static final int FORMER_OWNER = 268_435_470;
        private static final int DOOR = 22_190_001;

        private final Door fallen = mock(Door.class);
        private final Door whole = mock(Door.class);

        @BeforeEach
        void theCastle() {
            final IdManager ids = mock(IdManager.class);
            when(ids.handleOf(any()))
                    .thenAnswer(call -> (int) call.<UUID>getArgument(0).getLeastSignificantBits());
            bind(IdManager.class, IdManager::getInstance, ids);
            when(sieges.getSiegeLength()).thenReturn(Duration.ofHours(2));
            when(fallen.getId()).thenReturn(DOOR);
            when(whole.getId()).thenReturn(DOOR + 1);
            when(castle.getDoors()).thenReturn(List.of(fallen, whole));
        }

        private Siege restart(Duration begunBefore, int firstOwner) {
            when(sieges.getInterrupted(CASTLE_ID))
                    .thenReturn(InterruptedSiege.builder()
                            .course(CastleSiege.builder()
                                    .castleId(CASTLE_ID)
                                    .beganAt(
                                            Instant.ofEpochMilli(WorldLoopExtension.callInPass(ClockBridge::wallMillis))
                                                    .minus(begunBefore))
                                    .firstOwnerClanId(new UUID(0, firstOwner))
                                    .build())
                            .ruins(List.of(CastleSiegeRuin.builder()
                                    .id(new CastleSiegeRuin.Key(CASTLE_ID, Structure.DOOR, DOOR))
                                    .build()))
                            .headquarters(List.of())
                            .build());
            final Siege loaded = WorldLoopExtension.callInPass(() -> new Siege(castle));
            when(castle.getSiege()).thenReturn(loaded);
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.passAfter(Duration.ofMillis(20));
            return loaded;
        }

        @Test
        void siege_shouldGoOnUntilItsUsualEnd() {
            final Siege goesOn = restart(Duration.ofMinutes(90), OWNER);

            assertThat(goesOn.inProgress).isTrue();
            verify(zone).setActive(true);
            verify(sieges).takeUpInterrupted(CASTLE_ID);

            WorldLoopExtension.passAfter(Duration.ofMinutes(15));
            assertThat(goesOn.inProgress).isTrue();
            for (int second = 0; second < 16 * 60; second++) {
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            }
            assertThat(goesOn.inProgress).isFalse();
            verify(castle).updateClansReputation(OWNER);
        }

        @Test
        void siege_shouldLeaveTheFallenGateInRuins_andTheOthersWhole() {
            restart(Duration.ofMinutes(5), OWNER);

            verify(fallen).destroy();
            verify(whole, never()).destroy();
        }

        /** The registration still names the sides of the begin. */
        @Test
        void siege_shouldBeDefendedByTheOwnerOfNow_whenTheCastleHasChangedHands() {
            final int formerDefender = 268_435_471;
            when(sieges.getSiegeClans(CASTLE_ID))
                    .thenReturn(Map.of(OWNER, SiegeClanType.ATTACKER, formerDefender, SiegeClanType.DEFENDER));

            final Siege goesOn = restart(Duration.ofMinutes(5), FORMER_OWNER);

            WorldLoopExtension.runInPass(() -> {
                assertThat(goesOn.getDefenderClans())
                        .extracting(SiegeClan::getClanId)
                        .containsExactly(OWNER);
                assertThat(goesOn.getAttackerClans())
                        .extracting(SiegeClan::getClanId)
                        .containsExactlyInAnyOrder(FORMER_OWNER, formerDefender);
            });
        }

        @Test
        void siege_shouldEndOnce_whenItsEndHasPassedMeanwhile() {
            final Siege over = restart(Duration.ofHours(3), FORMER_OWNER);

            assertThat(over.inProgress).isFalse();
            verify(castle).updateClansReputation(FORMER_OWNER);
            verify(sieges).takeUpInterrupted(CASTLE_ID);
            verify(zone, never()).setActive(true);
        }
    }

    private void verifyOnlyTheStrangerWasSentAway(int times) {
        verify(stranger, times(times)).teleToLocation(TeleportWhereType.TOWN);
        verify(owner, never()).teleToLocation(any(TeleportWhereType.class));
        verify(observer, never()).teleToLocation(any(TeleportWhereType.class));
    }
}
