/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.Setting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.type.SiegeZone;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.TerritoryWarManager.Territory;
import app.l2nx.highfive.managers.TerritoryWarManager.TerritoryNPCSpawn;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.TerritoryWard;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.territory.TerritoryRegistrationRepository;
import app.l2nx.highfive.repository.territory.TerritoryStateRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarHeadquartersRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarRuinRepository;
import app.l2nx.highfive.repository.territory.model.TerritoryRegistrantType;
import app.l2nx.highfive.repository.territory.model.TerritoryRegistration;
import app.l2nx.highfive.repository.territory.model.TerritoryState;
import app.l2nx.highfive.repository.territory.model.TerritoryWar;
import app.l2nx.highfive.repository.territory.model.TerritoryWar.Course;
import app.l2nx.highfive.repository.territory.model.TerritoryWarRuin;
import app.l2nx.highfive.siege.CombatFlags;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.territory.TerritoryWarBegan;
import app.l2nx.highfive.territory.TerritoryWarEnded;
import app.l2nx.highfive.territory.TerritoryWarSettings;
import app.l2nx.highfive.territory.WarPoint;
import app.l2nx.highfive.territory.WarPointsOfPlayers;
import app.l2nx.highfive.territory.model.WarPoints;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class TerritoryWarManagerTest {
    private static final int CASTLE_ID = 3;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));

    private final List<Integer> standing = new ArrayList<>();
    private TerritoryWarManager manager;

    @BeforeEach
    void createManager() {
        new IdManager(registry);
        manager = new TerritoryWarManager(
                mock(TerritoryRegistrationRepository.class),
                mock(TerritoryStateRepository.class),
                mock(TerritoryWarRepository.class),
                mock(TerritoryWarRuinRepository.class),
                mock(TerritoryWarHeadquartersRepository.class),
                mock(JdbcAggregateOperations.class),
                Setting.of(TerritoryWarSettings.class).get());
    }

    @AfterEach
    void stopItsTimers() {
        // The loop is that of all tests here: a war left planned would begin in one of the next.
        Stream.of(manager.scheduledStartTWTask, manager.scheduledEndTWTask, manager.scheduledRewardOnlineTask)
                .filter(Objects::nonNull)
                .forEach(task -> task.cancel(false));
    }

    private void goDownInTheWarOf(Instant began) {
        goDownInTheWarOf(began, List.of());
    }

    private void goDownInTheWarOf(Instant began, List<TerritoryWarRuin> ruins) {
        ReflectionTestUtils.setField(manager, "lastWar", began);
        ReflectionTestUtils.setField(
                manager,
                "interrupted",
                InterruptedWar.builder().ruins(ruins).headquarters(List.of()).build());
    }

    private static Instant now() {
        return Instant.ofEpochMilli(WorldLoopExtension.callInPass(ClockBridge::wallMillis));
    }

    private static Player fighter(int objectId, Clan clan) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.getClan()).thenReturn(clan);
        when(player.getLevel()).thenReturn(85);
        when(player.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
        return player;
    }

    private void watchWhoStands() {
        manager = spy(manager);
        doAnswer(call -> {
                    final Integer id = call.getArgument(0);
                    final Npc npc = mock(Npc.class);
                    standing.add(id);
                    when(npc.deleteMe()).thenAnswer(_ -> standing.remove(id));
                    return npc;
                })
                .when(manager)
                .spawnNPC(anyInt(), any());
    }

    private Territory territoryWithPlacesForWards(int castleId) {
        final Territory territory = manager.new Territory(castleId);
        for (int i = 0; i < 9; i++) {
            territory.addWardSpawnPlace(new Location(0, 0, 0));
        }
        ((Int2ObjectMap<Territory>) ReflectionTestUtils.getField(manager, "territoryList")).put(castleId, territory);
        return territory;
    }

    @Nested
    class NpcsOfATerritory {
        private static final int CAPTAIN = 36_481;
        private static final int GUARD_OF_THE_FORT = 36_511;
        private static final int GUARD_OF_THE_CASTLE = 36_521;

        private Territory territory;

        @BeforeEach
        void placeThem() {
            watchWhoStands();
            territory = WorldLoopExtension.callInPass(() -> {
                final Territory own = manager.new Territory(CASTLE_ID);
                own.getSpawnList().add(new TerritoryNPCSpawn(CASTLE_ID, null, CAPTAIN, 0, null));
                own.getSpawnList().add(new TerritoryNPCSpawn(CASTLE_ID, null, GUARD_OF_THE_FORT, 1, null));
                own.getSpawnList().add(new TerritoryNPCSpawn(CASTLE_ID, null, GUARD_OF_THE_CASTLE, 2, null));
                return own;
            });
        }

        @Test
        void setOwnerClan_shouldBringThoseOfTheTown_whenTheCastleGetsItsFirstOwner() {
            WorldLoopExtension.runInPass(() -> territory.setOwnerClan(mock(Clan.class)));

            assertThat(standing).containsExactly(CAPTAIN);
        }

        @Test
        void setOwnerClan_shouldLeaveThoseOfTheTown_whenAnotherClanTakesTheCastle() {
            WorldLoopExtension.runInPass(() -> {
                territory.setOwnerClan(mock(Clan.class));
                territory.setOwnerClan(mock(Clan.class));
            });

            verify(manager, times(1)).spawnNPC(anyInt(), any());
            assertThat(standing).containsExactly(CAPTAIN);
        }

        @Test
        void setOwnerClan_shouldSendThoseOfTheTownAway_whenTheCastleHasNoOwnerAnyMore() {
            WorldLoopExtension.runInPass(() -> {
                territory.setOwnerClan(mock(Clan.class));
                territory.setOwnerClan(null);
            });

            assertThat(standing).isEmpty();
        }

        @Test
        void sendNpcsAway_shouldLeaveThoseOfTheFortTheirTurn_whenTheCastleLosesItsOwn() {
            try (BusyMassWork work = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    territory.bringNpcs(2);
                    territory.bringNpcs(1);
                    territory.sendNpcsAway(2);
                });
                assertThat(standing).isEmpty();

                work.end();
            }

            assertThat(standing).containsExactly(GUARD_OF_THE_FORT);
        }

        @Test
        void standingNpcs_shouldBeThoseThatHaveComeAndHaveNotFallen() {
            WorldLoopExtension.runInPass(() -> {
                ((Int2ObjectMap<Territory>) ReflectionTestUtils.getField(manager, "territoryList"))
                        .put(CASTLE_ID, territory);
                territory.setOwnerClan(mock(Clan.class));
                territory.bringNpcs(1);
                final Npc captain = territory.getSpawnList().get(0).getNpc();
                when(captain.isDead()).thenReturn(true);

                assertThat(manager.standingNpcs(CASTLE_ID + 80))
                        .containsExactly(territory.getSpawnList().get(1).getNpc());
            });
        }
    }

    @Nested
    class AddTerritoryWard {
        private static final int NEW_CASTLE_ID = CASTLE_ID + 1;
        private static final int WARD = CASTLE_ID + 80;

        private final Npc wardBefore = mock(Npc.class);
        private final Npc wardAfter = mock(Npc.class);
        private final ClientPort port = mock(ClientPort.class);
        private final Clan oldOwner = mock(Clan.class);
        private final Player member = fighter(1, oldOwner);
        private final Castle oldCastle = mock(Castle.class);
        private Territory oldTerritory;
        private Territory newTerritory;

        @BeforeEach
        void beginAWar() {
            doCallRealMethod().when(port).emitShared(any());
            when(member.getPort()).thenReturn(port);
            when(oldOwner.getCastleId()).thenReturn(CASTLE_ID);
            when(oldOwner.getOnlineMembers(0)).thenReturn(List.of(member));
            manager = spy(manager);
            manager.twInProgress = true;
            doReturn(wardAfter).when(manager).spawnNPC(anyInt(), any());
            WorldLoopExtension.runInPass(() -> {
                oldTerritory = territoryWithPlacesForWards(CASTLE_ID);
                oldTerritory.setOwnerClan(oldOwner);
                oldTerritory.getOwnedWard()[0].id = WARD;
                oldTerritory.getOwnedWard()[0].setNPC(wardBefore);
                newTerritory = territoryWithPlacesForWards(NEW_CASTLE_ID);
                openTheChannel();
            });
        }

        private void bringTheWardHome() {
            final CastleManager castles = mock(CastleManager.class);
            when(castles.getCastleById(CASTLE_ID)).thenReturn(oldCastle);
            when(castles.getCastleById(NEW_CASTLE_ID)).thenReturn(mock(Castle.class));
            try (MockedStatic<CastleManager> castleManager = mockStatic(CastleManager.class)) {
                castleManager.when(CastleManager::getInstance).thenReturn(castles);
                WorldLoopExtension.runInPass(() -> manager.addTerritoryWard(WARD, NEW_CASTLE_ID, CASTLE_ID, true));
            }
        }

        private void verifyCapturedBy(MessageParam captor) {
            verify(port)
                    .emit(MessageShown.of(
                            MessageKey.CLAN_S1_HAS_SUCCEEDED_IN_CAPTURING_S2_S_TERRITORY_WARD,
                            captor,
                            new MessageParam.Residence(WARD)));
        }

        @Test
        void addTerritoryWard_shouldMoveTheWardAndNameTheTerritory_whenTheNewTerritoryHasNoClan() {
            bringTheWardHome();

            WorldLoopExtension.runInPass(() -> {
                assertThat(newTerritory.getOwnedWardIds()).containsExactly(WARD);
                assertThat(newTerritory.getOwnedWard()[0].getNpc()).isSameAs(wardAfter);
                assertThat(oldTerritory.getOwnedWardIds()).isEmpty();
            });
            verify(wardBefore, atLeastOnce()).deleteMe();
            verify(oldCastle).giveResidentialSkills(member);
            verify(member).addExpAndSp(135_000, 13_500);
            verifyCapturedBy(new MessageParam.Residence(NEW_CASTLE_ID + 80));
        }

        @Test
        void addTerritoryWard_shouldNameTheClan_whenTheNewTerritoryHasOne() {
            final Clan newOwner = mock(Clan.class);
            when(newOwner.getName()).thenReturn("Captors");
            WorldLoopExtension.runInPass(() -> newTerritory.setOwnerClan(newOwner));

            bringTheWardHome();

            verifyCapturedBy(new MessageParam.Text("Captors"));
        }
    }

    @Nested
    class RegistrationRows {
        @Test
        void registrationRows_shouldHoldTheRegisteredClansAndMercenaries() {
            final UUID clanId = EntityIds.next();
            final Clan clan = mock(Clan.class);
            when(clan.getPersistentId()).thenReturn(clanId);
            final UUID characterId = EntityIds.next();
            final Player mercenary = mock(Player.class);
            when(mercenary.getObjectId()).thenReturn(registry.handleOf(characterId));
            when(mercenary.getLevel()).thenReturn(85);
            when(mercenary.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);

            final List<TerritoryRegistration> actual = WorldLoopExtension.callInPass(() -> {
                manager.registerClan(CASTLE_ID, clan);
                manager.registerMerc(CASTLE_ID, mercenary);
                return manager.registrationRows();
            });

            assertThat(actual)
                    .containsExactlyInAnyOrder(
                            new TerritoryRegistration(
                                    new TerritoryRegistration.Key(CASTLE_ID, clanId), TerritoryRegistrantType.CLAN),
                            new TerritoryRegistration(
                                    new TerritoryRegistration.Key(CASTLE_ID, characterId),
                                    TerritoryRegistrantType.MERCENARY));
        }
    }

    @Nested
    class CalcReward {
        private static final int TERRITORY = CASTLE_ID + 80;

        private final Instant war = now().minus(Duration.ofHours(1));

        private final Player fighter = mock(Player.class);

        @BeforeEach
        void endAWar() {
            lastWarBeganAt(war);
            final Int2ObjectMap<Territory> territories =
                    (Int2ObjectMap<Territory>) ReflectionTestUtils.getField(manager, "territoryList");
            WorldLoopExtension.runInPass(() -> {
                final Territory territory = manager.new Territory(CASTLE_ID);
                Arrays.fill(
                        (Object[]) ReflectionTestUtils.getField(territory, "ownedWard"), mock(TerritoryNPCSpawn.class));
                territory.getQuestDone()[0] = 12;
                territory.getQuestDone()[1] = 2;
                territories.put(CASTLE_ID, territory);
                WarPoints.KEY.attach(
                        fighter,
                        WarPoints.builder()
                                .warStartedAt(war)
                                .territoryId(TERRITORY)
                                .playerKills(60)
                                .quests(1)
                                .npcKills(3)
                                .catapultKills(2)
                                .wards(1)
                                .minutes(80)
                                .build());
            });
        }

        private void lastWarBeganAt(Instant start) {
            ReflectionTestUtils.setField(manager, "lastWar", start);
        }

        private int[] reward() {
            return WorldLoopExtension.callInPass(() -> manager.calcReward(fighter));
        }

        @Test
        void calcReward_shouldCountWhatTheFighterAndItsTerritoryHaveDone() {
            // Time, quest, players, NPCs, catapults, wards; the territory's NPC kills (max 10), captured wards.
            assertThat(reward()).containsExactly(TERRITORY, 7 + 7 + 5 + 3 + 4 + 5 + 10 + 2);
        }

        @Test
        void calcReward_shouldCountWhatWasDoneBefore_whenTheServerStartsAgainInTheMiddleOfAWar() {
            final int[] before = reward();
            goDownInTheWarOf(war);

            WorldLoopExtension.runInPass(manager::takeUp);

            assertThat(WorldLoopExtension.callInPass(manager::getTWStartTimeInMillis))
                    .isEqualTo(war.toEpochMilli());
            assertThat(reward()).isEqualTo(before);
        }

        @Test
        void takeUp_shouldBeginLate_whenTheServerWasDownAtTheHourOfTheWar() {
            ReflectionTestUtils.setField(manager, "nextWar", war);

            WorldLoopExtension.runInPass(manager::takeUp);

            assertThat(WorldLoopExtension.callInPass(manager::getTWStartTimeInMillis))
                    .isEqualTo(war.toEpochMilli());
        }

        @Test
        void calcReward_shouldGiveNothing_forAnEarlierWar() {
            lastWarBeganAt(war.plus(Duration.ofDays(14)));

            assertThat(reward()).containsExactly(0, 0);
        }

        @Test
        void calcReward_shouldGiveNothing_twice() {
            WorldLoopExtension.runInPass(() -> WarPointsOfPlayers.take(fighter));

            assertThat(reward()).containsExactly(0, 0);
        }
    }

    @Nested
    class TakeUp {
        private static final Duration UNTIL_THE_END = Duration.ofSeconds(1);
        private static final Duration UNTIL_THE_CHANNEL_CLOSES = Duration.ofMinutes(10);

        private final Player fighter = fighter(1, mock(Clan.class));
        private final Player mercenary = fighter(2, null);

        private void startAfterAMissedWar(Duration untilTheNextWar) {
            final Instant now = now();
            ReflectionTestUtils.setField(manager, "nextWar", now.plus(untilTheNextWar));
            goDownInTheWarOf(now.minus(Duration.ofDays(14)));
            WorldLoopExtension.runInPass(() -> {
                manager.registerClan(CASTLE_ID, fighter.getClan());
                manager.takeUp();
            });
            WorldLoopExtension.passAfter(UNTIL_THE_END);
        }

        private int territoryOf(Player player) {
            return WorldLoopExtension.callInPass(() -> manager.getRegisteredTerritoryId(player));
        }

        @Test
        void takeUp_shouldCloseTheChannelTenMinutesAfterTheEnd_whenTheWarIsOverByNow() {
            try (MockedStatic<CastleManager> castles = mockStatic(CastleManager.class)) {
                castles.when(CastleManager::getInstance).thenReturn(mock(CastleManager.class));
                startAfterAMissedWar(Duration.ofDays(1));

                WorldLoopExtension.passAfter(UNTIL_THE_CHANNEL_CLOSES.minusSeconds(1));
                assertThat(territoryOf(fighter)).isEqualTo(80 + CASTLE_ID);

                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                assertThat(WorldLoopExtension.callInPass(manager::isTWChannelOpen))
                        .isFalse();
            }
        }

        @Test
        void takeUp_shouldLeaveTheChannelOfTheNextWarOpen_whenItOpensWithinTheseTenMinutes() {
            final Player next = fighter(2, mock(Clan.class));

            try (MockedStatic<CastleManager> castles = mockStatic(CastleManager.class)) {
                castles.when(CastleManager::getInstance).thenReturn(mock(CastleManager.class));
                startAfterAMissedWar(Duration.ofMinutes(17));
                WorldLoopExtension.runInPass(() -> manager.registerClan(CASTLE_ID, next.getClan()));

                WorldLoopExtension.passAfter(UNTIL_THE_CHANNEL_CLOSES);

                assertThat(territoryOf(next)).isEqualTo(80 + CASTLE_ID);
            }
        }

        private void startWithRegistrationsForTheWarOf(Instant planned) {
            ReflectionTestUtils.setField(manager, "nextWar", planned);
            try (MockedStatic<CastleManager> castles = mockStatic(CastleManager.class)) {
                castles.when(CastleManager::getInstance).thenReturn(mock(CastleManager.class));
                WorldLoopExtension.runInPass(() -> {
                    manager.registerClan(CASTLE_ID, fighter.getClan());
                    manager.registerMerc(CASTLE_ID, mercenary);
                    manager.takeUp();
                });
            }
        }

        @Test
        void takeUp_shouldPlanTheNextWarWithoutRegistrations_whenThePlannedOneWasMissed() {
            final Instant now = now();

            startWithRegistrationsForTheWarOf(now.minus(Duration.ofHours(3)));

            WorldLoopExtension.runInPass(() -> {
                assertThat(manager.getRegisteredClans(CASTLE_ID)).isEmpty();
                assertThat(manager.getRegisteredMercenaries(CASTLE_ID)).isEmpty();
                assertThat(manager.getPlannedStart()).isAfter(now);
            });
        }

        @Test
        void takeUp_shouldKeepTheRegistrationsAndTheDate_whenThePlannedWarIsAhead() {
            final Instant tomorrow = now().plus(Duration.ofDays(1));

            startWithRegistrationsForTheWarOf(tomorrow);

            WorldLoopExtension.runInPass(() -> {
                assertThat(manager.getRegisteredClans(CASTLE_ID)).containsExactly(fighter.getClan());
                assertThat(manager.getRegisteredMercenaries(CASTLE_ID)).containsExactly(mercenary.getObjectId());
                assertThat(manager.getPlannedStart()).isEqualTo(tomorrow);
            });
        }
    }

    @Nested
    class PlanWar {
        @BeforeEach
        void openTheChannelOfAWarInFifteenMinutes() {
            moveTheWarTo(Duration.ofMinutes(15));
            assertThat(isChannelOpen()).isTrue();
        }

        private void moveTheWarTo(Duration ahead) {
            WorldLoopExtension.runInPass(() -> manager.planWar(ClockBridge.wallMillis() + ahead.toMillis()));
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        }

        private boolean isChannelOpen() {
            return WorldLoopExtension.callInPass(manager::isTWChannelOpen);
        }

        @Test
        void planWar_shouldCloseTheChannel_whenTheWarIsMovedToTheNextDay() {
            moveTheWarTo(Duration.ofDays(1));

            assertThat(isChannelOpen()).isFalse();
        }

        @Test
        void planWar_shouldLeaveTheChannelOpen_whenTheWarStillBeginsWithinTwentyMinutes() {
            moveTheWarTo(Duration.ofMinutes(10));

            assertThat(isChannelOpen()).isTrue();
        }
    }

    @Nested
    class GetPlannedStart {
        @Test
        void getPlannedStart_shouldBeTheBeginningOfTheWarThatGoesOn_whenNoneIsPlanned() {
            final Instant began = now().minus(Duration.ofHours(1));
            goDownInTheWarOf(began);

            WorldLoopExtension.runInPass(() -> {
                manager.takeUp();

                assertThat(manager.getPlannedStart()).isEqualTo(began);
            });
        }
    }

    @Nested
    class EndTerritoryWar {
        @Test
        void endTerritoryWar_shouldForgetTheHeadquarters() {
            final Int2ObjectMap<Territory> territories =
                    (Int2ObjectMap<Territory>) ReflectionTestUtils.getField(manager, "territoryList");
            // A war needs two of them.
            for (int castleId : List.of(CASTLE_ID, CASTLE_ID + 1)) {
                final Territory territory = manager.new Territory(castleId);
                Arrays.fill(
                        (Object[]) ReflectionTestUtils.getField(territory, "ownedWard"), mock(TerritoryNPCSpawn.class));
                territories.put(castleId, territory);
            }
            final Clan clan = mock(Clan.class);
            when(clan.getCastleId()).thenReturn(CASTLE_ID);
            final SiegeFlag headquarters = mock(SiegeFlag.class);
            final Castle castle = mock(Castle.class, RETURNS_DEEP_STUBS);
            when(castle.getOwnerId()).thenReturn(1);
            final CastleManager castles = mock(CastleManager.class);
            when(castles.getCastleById(anyInt())).thenReturn(castle);
            final FortManager forts = mock(FortManager.class);
            when(forts.getFortById(anyInt())).thenReturn(mock(Fort.class, RETURNS_DEEP_STUBS));

            try (MockedStatic<CastleManager> castleManager = mockStatic(CastleManager.class);
                    MockedStatic<FortManager> fortManager = mockStatic(FortManager.class)) {
                castleManager.when(CastleManager::getInstance).thenReturn(castles);
                fortManager.when(FortManager::getInstance).thenReturn(forts);
                WorldLoopExtension.runInPass(() -> {
                    manager.setHQForClan(clan, headquarters);
                    manager.endTerritoryWar();

                    assertThat(manager.getHQForClan(clan)).isNull();
                });
            }

            verify(headquarters).deleteMe();
        }
    }

    @Nested
    class EndAWarThatHasBegun {
        private static final int OTHER_CASTLE_ID = CASTLE_ID + 1;
        private static final int CASTLE_WITHOUT_OWNER_ID = CASTLE_ID + 2;
        private static final int FORT_OF_CASTLE = 100;
        private static final int GUARD_OF_THE_FORT = 36_511;
        private static final int GUARD_OF_THE_CASTLE = 36_521;

        private final CastleManager castles = mock(CastleManager.class);
        private final FortManager forts = mock(FortManager.class);
        private final Set<Npc> standingWards = new HashSet<>();

        @BeforeEach
        void placeTerritories() {
            watchWhoStands();
            WorldLoopExtension.runInPass(() -> {
                place(CASTLE_ID);
                place(OTHER_CASTLE_ID);
                place(CASTLE_WITHOUT_OWNER_ID);
                giveOwner(CASTLE_ID);
                giveOwner(OTHER_CASTLE_ID);
            });
        }

        private void place(int castleId) {
            final int fortId = FORT_OF_CASTLE + castleId;
            final Territory territory = territoryWithPlacesForWards(castleId);
            territory.fortId = fortId;
            territory.getSpawnList().add(new TerritoryNPCSpawn(castleId, null, GUARD_OF_THE_FORT, 1, null));
            territory.getSpawnList().add(new TerritoryNPCSpawn(castleId, null, GUARD_OF_THE_CASTLE, 2, null));

            final Castle castle = mock(Castle.class);
            when(castle.getZone()).thenReturn(new SiegeZone(castleId));
            when(castle.getSiege()).thenReturn(mock(Siege.class));
            when(castles.getCastleById(castleId)).thenReturn(castle);
            final Fort fort = mock(Fort.class);
            when(fort.getZone()).thenReturn(new SiegeZone(fortId));
            when(fort.getSiege()).thenReturn(mock(FortSiege.class));
            when(forts.getFortById(fortId)).thenReturn(fort);
        }

        private void giveOwner(int castleId) {
            when(castles.getCastleById(castleId).getOwnerId()).thenReturn(1);
            manager.getTerritory(castleId).setOwnerClan(mock(Clan.class));
        }

        private void dissolveOwner(int castleId) {
            when(castles.getCastleById(castleId).getOwnerId()).thenReturn(0);
            manager.getTerritory(castleId).setOwnerClan(null);
        }

        private void placeItsWard(int castleId) {
            final TerritoryNPCSpawn place = manager.getTerritory(castleId).getOwnedWard()[0];
            place.id = castleId + 80;
            place.setNPC(ward());
        }

        private Npc ward() {
            final Npc ward = mock(Npc.class);
            final Spawn spawn = mock(Spawn.class);
            when(ward.getSpawn()).thenReturn(spawn);
            when(ward.isSpawned()).thenAnswer(_ -> standingWards.contains(ward));
            when(ward.deleteMe()).thenAnswer(_ -> standingWards.remove(ward));
            when(spawn.doSpawn(false)).thenAnswer(_ -> {
                final Npc next = ward();
                standingWards.add(next);
                return next;
            });
            return ward;
        }

        private Npc wardOf(int castleId) {
            return manager.getTerritory(castleId).getOwnedWard()[0].getNpc();
        }

        private Fort fortOf(int castleId) {
            return forts.getFortById(FORT_OF_CASTLE + castleId);
        }

        private Door gateOf(int castleId, int doorId) {
            final Door gate = mock(Door.class);
            when(gate.getId()).thenReturn(doorId);
            final Castle castle = castles.getCastleById(castleId);
            when(castle.getDoors()).thenReturn(List.of(gate));
            return gate;
        }

        private SiegeZone zoneOfTheBesieged(boolean castle) {
            return castle
                    ? castles.getCastleById(CASTLE_ID).getZone()
                    : fortOf(CASTLE_ID).getZone();
        }

        @SuppressWarnings("unchecked")
        private static Map<Integer, Creature> charactersOf(SiegeZone zone) {
            return (Map<Integer, Creature>) ReflectionTestUtils.getField(zone, "characters");
        }

        private void besiege(boolean castle, Siegable ownSiege) {
            if (castle) {
                final Siege siege = castles.getCastleById(CASTLE_ID).getSiege();
                when(siege.isUnderWay()).thenReturn(true);
            } else {
                final FortSiege siege = fortOf(CASTLE_ID).getSiege();
                when(siege.isUnderWay()).thenReturn(true);
            }
            zoneOfTheBesieged(castle).setSiegeInstance(ownSiege);
            zoneOfTheBesieged(castle).setActive(true);
        }

        private void verifyGatesReset(boolean ofTheCastle, boolean reset) {
            if (ofTheCastle) {
                verify(castles.getCastleById(CASTLE_ID), times(reset ? 1 : 0)).spawnDoor();
            } else {
                verify(fortOf(CASTLE_ID), times(reset ? 1 : 0)).resetDoors();
            }
        }

        private void playAWar(Runnable course) {
            withManagers(() -> {
                WorldLoopExtension.runInPass(manager::startTerritoryWar);
                WorldLoopExtension.runInPass(course);
                WorldLoopExtension.runInPass(manager::endTerritoryWar);
            });
        }

        private void withManagers(Runnable body) {
            try (MockedStatic<CastleManager> castleManager = mockStatic(CastleManager.class);
                    MockedStatic<FortManager> fortManager = mockStatic(FortManager.class)) {
                castleManager.when(CastleManager::getInstance).thenReturn(castles);
                fortManager.when(FortManager::getInstance).thenReturn(forts);
                body.run();
            }
        }

        private void assertZones(int castleId, boolean active, Siegable siege) {
            assertThat(List.of(
                            castles.getCastleById(castleId).getZone(),
                            forts.getFortById(FORT_OF_CASTLE + castleId).getZone()))
                    .extracting("activeSiege", "siege")
                    .containsOnly(tuple(active, siege));
        }

        /** What the world is told of the war, and whether the war is on at that moment. */
        private List<Tuple> listenToTheWorld(Runnable course) {
            final List<Tuple> facts = new ArrayList<>();
            try (MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class)) {
                events.when(() -> DomainEvents.publish(any()))
                        .thenAnswer(call -> facts.add(tuple(call.getArgument(0), manager.isTWInProgress())));
                course.run();
            }
            return facts;
        }

        @Test
        void war_shouldTellTheWorld_onceOfItsBeginAndOnceOfItsEnd() {
            final List<Tuple> told = listenToTheWorld(() -> playAWar(() -> {}));

            assertThat(told)
                    .containsExactly(tuple(new TerritoryWarBegan(), true), tuple(new TerritoryWarEnded(), false));
        }

        @Test
        void startTerritoryWar_shouldTellNothing_whenOnlyOneCastleHasAnOwner() {
            WorldLoopExtension.runInPass(() -> dissolveOwner(OTHER_CASTLE_ID));

            final List<Tuple> told = listenToTheWorld(
                    () -> withManagers(() -> WorldLoopExtension.runInPass(manager::startTerritoryWar)));

            assertThat(told).isEmpty();
        }

        @Test
        void takeUp_shouldTellTheWorldOfTheBegin_whenTheWarGoesOnAfterARestart() {
            goDownInTheWarOf(now().minus(Duration.ofHours(1)));

            final List<Tuple> told = listenToTheWorld(() -> withManagers(() -> {
                WorldLoopExtension.runInPass(manager::takeUp);
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            }));

            assertThat(told).containsExactly(tuple(new TerritoryWarBegan(), true));
        }

        private void slayTheGuardOfTheFort() {
            WorldLoopExtension.runInPass(() -> {
                final Npc guard = manager.getTerritory(CASTLE_ID)
                        .getSpawnList()
                        .getFirst()
                        .getNpc();
                manager.countFallen(fighter(1, mock(Clan.class)), guard, CASTLE_ID + 80);
            });
        }

        private List<Integer> fallenOf(int castleId) {
            return stateOf(castleId).fallenNpcs();
        }

        private TerritoryState stateOf(int castleId) {
            return WorldLoopExtension.callInPass(manager::stateRows).stream()
                    .filter(state -> state.territoryId() == castleId + 80)
                    .findFirst()
                    .orElseThrow();
        }

        @Test
        void startTerritoryWar_shouldForgetTheLastWar_alsoWhereNobodyOwnsTheCastleNow() {
            WorldLoopExtension.runInPass(() -> {
                final Territory territory = manager.getTerritory(CASTLE_WITHOUT_OWNER_ID);
                territory.getQuestDone()[0] = 3;
                territory.getQuestDone()[1] = 1;
                ReflectionTestUtils.setField(territory, "catapultDestroyed", true);
                ReflectionTestUtils.setField(territory.getSpawnList().getFirst(), "fallen", true);
            });

            withManagers(() -> WorldLoopExtension.runInPass(manager::startTerritoryWar));

            final TerritoryState state = stateOf(CASTLE_WITHOUT_OWNER_ID);
            assertThat(state.npcKillCount()).isZero();
            assertThat(state.capturedWardCount()).isZero();
            assertThat(state.catapultDestroyed()).isFalse();
            assertThat(state.fallenNpcs()).isEmpty();
        }

        @Test
        void takeUp_shouldLeaveOutTheNpcsThatHaveFallenInTheWar() {
            withManagers(() -> {
                WorldLoopExtension.runInPass(manager::startTerritoryWar);
                slayTheGuardOfTheFort();
                goDownInTheWarOf(now().minus(Duration.ofHours(1)));
                WorldLoopExtension.runInPass(() -> {
                    manager.twInProgress = false;
                    manager.getAllTerritories().forEach(territory -> {
                        territory.sendNpcsAway(1);
                        territory.sendNpcsAway(2);
                    });
                });
                assertThat(standing).isEmpty();

                WorldLoopExtension.runInPass(manager::takeUp);
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            });

            assertThat(standing).containsExactlyInAnyOrder(GUARD_OF_THE_CASTLE, GUARD_OF_THE_FORT, GUARD_OF_THE_CASTLE);
            assertThat(fallenOf(CASTLE_ID)).containsExactly(0);
            assertThat(fallenOf(OTHER_CASTLE_ID)).isEmpty();
        }

        @Test
        void startTerritoryWar_shouldBringAllNpcs_whateverHasFallenInTheWarBefore() {
            playAWar(this::slayTheGuardOfTheFort);

            withManagers(() -> WorldLoopExtension.runInPass(manager::startTerritoryWar));

            assertThat(standing)
                    .containsExactlyInAnyOrder(
                            GUARD_OF_THE_FORT, GUARD_OF_THE_CASTLE, GUARD_OF_THE_FORT, GUARD_OF_THE_CASTLE);
            assertThat(fallenOf(CASTLE_ID)).isEmpty();
        }

        @Test
        void takeUp_shouldTellTheWorldOfTheEnd_whenTheServerMissedIt() {
            goDownInTheWarOf(now().minus(Duration.ofHours(3)));

            final List<Tuple> told = listenToTheWorld(() -> withManagers(() -> {
                WorldLoopExtension.runInPass(manager::takeUp);
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            }));

            assertThat(told).containsExactly(tuple(new TerritoryWarEnded(), false));
        }

        @ParameterizedTest
        @ValueSource(ints = {1, 2})
        void endTerritoryWar_shouldCleanUpEveryTerritoryThatBegan_whenClansWereDissolvedInTheWar(int dissolved) {
            final List<Integer> begun = List.of(CASTLE_ID, OTHER_CASTLE_ID);
            final SiegeFlag headquarters = mock(SiegeFlag.class);

            playAWar(() -> {
                assertThat(standing)
                        .containsExactlyInAnyOrder(
                                GUARD_OF_THE_CASTLE, GUARD_OF_THE_CASTLE, GUARD_OF_THE_FORT, GUARD_OF_THE_FORT);
                begun.forEach(castleId -> assertZones(castleId, true, manager));
                begun.forEach(castleId -> manager.getTerritory(castleId).setHQ(headquarters));
                begun.stream().limit(dissolved).forEach(this::dissolveOwner);
            });

            begun.forEach(castleId -> assertZones(castleId, false, null));
            assertThat(standing).isEmpty();
            verify(headquarters, times(2)).deleteMe();
        }

        @Test
        void endTerritoryWar_shouldTakeOnlyTheHeadquartersAndWards_whereTheCastleGotItsFirstOwnerInTheWar() {
            final Siegable ownSiege = mock(Siegable.class);
            final Npc ward = mock(Npc.class);
            when(ward.isSpawned()).thenReturn(true);
            final SiegeFlag headquarters = mock(SiegeFlag.class);

            playAWar(() -> {
                for (SiegeZone zone : List.of(
                        castles.getCastleById(CASTLE_WITHOUT_OWNER_ID).getZone(),
                        forts.getFortById(FORT_OF_CASTLE + CASTLE_WITHOUT_OWNER_ID)
                                .getZone())) {
                    zone.setSiegeInstance(ownSiege);
                    zone.setActive(true);
                }
                giveOwner(CASTLE_WITHOUT_OWNER_ID);
                manager.getTerritory(CASTLE_WITHOUT_OWNER_ID).setHQ(headquarters);
                manager.getTerritory(CASTLE_WITHOUT_OWNER_ID).getOwnedWard()[0].setNPC(ward);
                dissolveOwner(CASTLE_ID);
                dissolveOwner(OTHER_CASTLE_ID);
            });

            assertZones(CASTLE_WITHOUT_OWNER_ID, true, ownSiege);
            verify(headquarters).deleteMe();
            verify(ward).decayMe();
        }

        @Test
        void endTerritoryWar_shouldResetTheGatesOfTheFortsThatWereInTheWar() {
            final Fort fort = fortOf(CASTLE_ID);
            final Fort otherFort = fortOf(OTHER_CASTLE_ID);

            playAWar(() -> clearInvocations(fort, otherFort));

            verify(fort).resetDoors();
            verify(otherFort).resetDoors();
            verify(fortOf(CASTLE_WITHOUT_OWNER_ID), never()).resetDoors();
        }

        @ParameterizedTest(name = "the castle: {0}")
        @ValueSource(booleans = {true, false})
        void startTerritoryWar_shouldLeaveAResidenceAlone_whenItsOwnSiegeIsInProgress(boolean castle) {
            final Siegable ownSiege = mock(Siegable.class);
            final int itsGuard = castle ? GUARD_OF_THE_CASTLE : GUARD_OF_THE_FORT;
            final int otherGuard = castle ? GUARD_OF_THE_FORT : GUARD_OF_THE_CASTLE;
            WorldLoopExtension.runInPass(() -> besiege(castle, ownSiege));

            withManagers(() -> {
                WorldLoopExtension.runInPass(manager::startTerritoryWar);

                assertThat(standing).containsExactlyInAnyOrder(itsGuard, otherGuard, otherGuard);
                verifyGatesReset(castle, false);
                verifyGatesReset(!castle, true);
                assertThat(List.of(zoneOfTheBesieged(castle), zoneOfTheBesieged(!castle)))
                        .extracting("activeSiege", "siege")
                        .containsExactly(tuple(true, ownSiege), tuple(true, manager));
                assertZones(OTHER_CASTLE_ID, true, manager);
            });
        }

        @ParameterizedTest(name = "the castle: {0}")
        @ValueSource(booleans = {true, false})
        void endTerritoryWar_shouldLeaveAResidenceToItsOwnSiege_whenThatBeganInTheWar(boolean castle) {
            final Siegable ownSiege = mock(Siegable.class);

            playAWar(() -> {
                clearInvocations(castles.getCastleById(CASTLE_ID), fortOf(CASTLE_ID));
                besiege(castle, ownSiege);
            });

            assertThat(standing).isEmpty();
            verifyGatesReset(castle, false);
            verifyGatesReset(!castle, true);
            assertThat(List.of(zoneOfTheBesieged(castle), zoneOfTheBesieged(!castle)))
                    .extracting("activeSiege", "siege")
                    .containsExactly(tuple(true, ownSiege), tuple(false, null));
            assertZones(OTHER_CASTLE_ID, false, null);
        }

        @ParameterizedTest(name = "the castle: {0}")
        @ValueSource(booleans = {true, false})
        void endTerritoryWar_shouldLeaveWhoStandsInAnotherSiege_toTheSideOfThatSiege(boolean castle) {
            final Player inside = mock(Player.class);

            try (MockedStatic<SiegeSides> sides = mockStatic(SiegeSides.class)) {
                playAWar(() -> {
                    besiege(castle, mock(Siegable.class));
                    charactersOf(zoneOfTheBesieged(castle)).put(1, inside);
                    charactersOf(zoneOfTheBesieged(!castle)).put(2, mock(Player.class));
                });

                final InOrder order = inOrder(SiegeSides.class);
                order.verify(sides, SiegeSides::territoryWarEnded);
                order.verify(sides, () -> SiegeSides.sideChanged(inside));
                sides.verify(() -> SiegeSides.sideChanged(any()), times(1));
            }
        }

        @ParameterizedTest(name = "its own siege is in progress: {0}")
        @ValueSource(booleans = {true, false})
        void territoryCatapultDestroyed_shouldOpenTheGates_onlyWithoutASiegeOfTheCastle(boolean besieged) {
            final Door gate = gateOf(CASTLE_ID, 1);

            playAWar(() -> {
                if (besieged) {
                    besiege(true, mock(Siegable.class));
                }
                try (MockedStatic<Doors> doors = mockStatic(Doors.class)) {
                    manager.territoryCatapultDestroyed(CASTLE_ID);

                    doors.verify(() -> Doors.open(gate), times(besieged ? 0 : 1));
                }
                assertThat(standing)
                        .as("the guard of this castle has left")
                        .containsExactlyInAnyOrder(GUARD_OF_THE_CASTLE, GUARD_OF_THE_FORT, GUARD_OF_THE_FORT);
            });
        }

        @Test
        void ruinRows_shouldLeaveOutTheGates_whichFellInAnotherSiege() {
            final Door gateOfTheCastle = gateOf(CASTLE_ID, 1);
            final Door gateOfTheFort = mock(Door.class);
            when(gateOfTheFort.getId()).thenReturn(2);
            when(fortOf(CASTLE_ID).getDoors()).thenReturn(List.of(gateOfTheFort));
            final Door gateAtWar = gateOf(OTHER_CASTLE_ID, 3);
            for (Door gate : List.of(gateOfTheCastle, gateOfTheFort, gateAtWar)) {
                when(gate.isDead()).thenReturn(true);
            }

            playAWar(() -> {
                besiege(true, mock(Siegable.class));
                besiege(false, mock(Siegable.class));

                assertThat(manager.ruinRows()).containsExactly(new TerritoryWarRuin(3));
            });
        }

        @Test
        void startTerritoryWar_shouldListTheWardOfACastleWithoutOwner_whenItStands() {
            final TerritoryWarSettings shipped =
                    Setting.of(TerritoryWarSettings.class).get();
            ReflectionTestUtils.setField(
                    manager,
                    "settings",
                    new TerritoryWarSettings(
                            shipped.length(),
                            shipped.wardCarrierVulnerableInPeaceZone(),
                            true,
                            shipped.wardsGoHomeAtTheStart(),
                            shipped.badges()));
            WorldLoopExtension.runInPass(() -> {
                placeItsWard(CASTLE_WITHOUT_OWNER_ID);
                standingWards.add(wardOf(CASTLE_WITHOUT_OWNER_ID));
            });

            playAWar(() -> assertThat(manager.getAllTerritoryWards())
                    .extracting(TerritoryWard::getTerritoryId, TerritoryWard::getOwnerCastleId, TerritoryWard::getNpc)
                    .containsExactly(tuple(
                            CASTLE_WITHOUT_OWNER_ID + 80, CASTLE_WITHOUT_OWNER_ID, wardOf(CASTLE_WITHOUT_OWNER_ID))));

            WorldLoopExtension.runInPass(
                    () -> assertThat(standingWards).containsExactly(wardOf(CASTLE_WITHOUT_OWNER_ID)));
        }

        @Test
        void startTerritoryWar_shouldBringAndListOnlyTheWardsOfCastlesWithAnOwner_whenNoneStands() {
            WorldLoopExtension.runInPass(() -> {
                placeItsWard(CASTLE_ID);
                placeItsWard(OTHER_CASTLE_ID);
                placeItsWard(CASTLE_WITHOUT_OWNER_ID);
            });

            playAWar(() -> {
                assertThat(standingWards).containsExactlyInAnyOrder(wardOf(CASTLE_ID), wardOf(OTHER_CASTLE_ID));
                assertThat(manager.getAllTerritoryWards())
                        .extracting(TerritoryWard::getNpc)
                        .containsExactly(wardOf(CASTLE_ID), wardOf(OTHER_CASTLE_ID));
            });
        }

        @Test
        void addClanFlag_shouldLeaveOneFlagOfTheClan_untilTheWarEnds() {
            final Clan clan = mock(Clan.class);
            when(clan.getCastleId()).thenReturn(CASTLE_ID);
            final SiegeFlag older = mock(SiegeFlag.class);
            final SiegeFlag newer = mock(SiegeFlag.class);
            final SiegeFlag ofAnotherClan = mock(SiegeFlag.class);
            final SiegeFlag outpost = mock(SiegeFlag.class);

            playAWar(() -> {
                manager.setHQForClan(clan, outpost);
                manager.addClanFlag(mock(Clan.class), ofAnotherClan);
                manager.addClanFlag(clan, older);
                manager.addClanFlag(clan, newer);

                verify(older).deleteMe();
                assertThat(manager.getFlagForClan(clan)).isSameAs(newer);
                for (SiegeFlag flag : List.of(newer, ofAnotherClan, outpost)) {
                    verify(flag, never()).deleteMe();
                }
            });

            verify(newer).deleteMe();
        }

        @Nested
        class AtItsHour {
            private static final Duration LENGTH = Duration.ofHours(2);
            private static final Duration STEP = Duration.ofSeconds(10);
            private static final Duration HALF_A_SECOND = Duration.ofMillis(500);

            private final List<MessageKey> told = new ArrayList<>();

            @BeforeEach
            void listen() {
                when(castles.hasOwnedCastle()).thenReturn(true);
                doAnswer(call -> told.add(call.<MessageShown>getArgument(0).key()))
                        .when(manager)
                        .announceToParticipants(any(), anyInt(), anyInt());
            }

            private void listening(Runnable body) {
                withManagers(() -> {
                    try (MockedStatic<World> world = mockStatic(World.class)) {
                        world.when(() -> World.broadcastToAllOnlinePlayers(any(MessageShown.class)))
                                .thenAnswer(call -> told.add(
                                        call.<MessageShown>getArgument(0).key()));
                        body.run();
                    }
                });
            }

            private Instant reachTheUsualHour(Duration late) {
                final Duration ahead = Duration.ofSeconds(30);
                final ZonedDateTime saturday =
                        now().atZone(ZoneOffset.UTC).plusDays(1).with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY));
                final Instant hour =
                        saturday.truncatedTo(ChronoUnit.DAYS).withHour(20).toInstant();
                WorldLoopExtension.passAfter(Duration.between(now(), hour.minus(ahead)));
                WorldLoopExtension.runInPass(() -> manager.planWar(hour.toEpochMilli()));
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                WorldLoopExtension.passAfter(ahead.minusSeconds(1).plus(late));
                return hour;
            }

            private void passThrough(Duration time) {
                for (Duration left = time; left.isPositive(); left = left.minus(STEP)) {
                    WorldLoopExtension.passAfter(STEP);
                }
            }

            private boolean isWarOn() {
                return WorldLoopExtension.callInPass(manager::isTWInProgress);
            }

            @ParameterizedTest
            @ValueSource(longs = {0, 1})
            void startTask_shouldPlanTheNextWarAndEndNothing_whenOnlyOneCastleHasAnOwner(long millisLate) {
                WorldLoopExtension.runInPass(() -> {
                    dissolveOwner(OTHER_CASTLE_ID);
                    manager.registerClan(CASTLE_WITHOUT_OWNER_ID, mock(Clan.class));
                });

                listening(() -> {
                    final Instant hour = reachTheUsualHour(Duration.ofMillis(millisLate));

                    WorldLoopExtension.runInPass(() -> {
                        assertThat(manager.isTWInProgress()).isFalse();
                        assertThat(manager.isTWChannelOpen()).isFalse();
                        assertThat(manager.getRegisteredClans(CASTLE_WITHOUT_OWNER_ID))
                                .isEmpty();
                        assertThat(Instant.ofEpochMilli(manager.getTWStartTimeInMillis()))
                                .isEqualTo(hour.plus(Duration.ofDays(14)));
                    });
                    passThrough(LENGTH.plus(STEP));
                });

                assertThat(told).containsExactly(MessageKey.THE_TERRITORY_WAR_BEGINS_IN_1_MINUTE);
            }

            @Test
            void startTask_shouldCountDownToTheEnd_whenTwoCastlesHaveAnOwner() {
                listening(() -> {
                    reachTheUsualHour(Duration.ZERO);
                    passThrough(LENGTH.minus(STEP));
                    assertThat(isWarOn()).isTrue();

                    passThrough(STEP);
                    assertThat(isWarOn()).isFalse();
                });

                assertThat(told)
                        .containsExactly(
                                MessageKey.THE_TERRITORY_WAR_BEGINS_IN_1_MINUTE,
                                MessageKey.TERRITORY_WAR_HAS_BEGUN,
                                MessageKey.THE_TERRITORY_WAR_WILL_END_IN_S1_HOUR_S,
                                MessageKey.THE_TERRITORY_WAR_WILL_END_IN_S1_MINUTE_S,
                                MessageKey.THE_TERRITORY_WAR_WILL_END_IN_S1_MINUTE_S,
                                MessageKey.THE_TERRITORY_WAR_WILL_END_IN_S1_MINUTE_S,
                                MessageKey.S1_SECOND_S_TO_THE_END_OF_TERRITORY_WAR,
                                MessageKey.TERRITORY_WAR_HAS_ENDED);
            }

            @ParameterizedTest
            @CsvSource({
                "PT2H, THE_TERRITORY_WAR_WILL_END_IN_S1_HOUR_S, 2",
                "PT3H, THE_TERRITORY_WAR_WILL_END_IN_S1_HOUR_S, 3",
                "PT90M, THE_TERRITORY_WAR_WILL_END_IN_S1_MINUTE_S, 90",
                "PT60M, THE_TERRITORY_WAR_WILL_END_IN_S1_MINUTE_S, 60"
            })
            void startTask_shouldSayTheLengthOfTheWar_whenItHasBegun(Duration length, MessageKey message, int number) {
                setLength(length);

                listening(() -> {
                    reachTheUsualHour(Duration.ZERO);
                    WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                });

                verifyAnnounced(message, number);
            }

            @Test
            void war_shouldGiveAPointForEachMinute_toWhoFights() {
                final Player fighter = fighter(1, mock(Clan.class));
                final Player stranger = fighter(2, null);
                WorldLoopExtension.runInPass(() -> {
                    WarPoints.KEY.attach(fighter, WarPoints.NONE);
                    WarPoints.KEY.attach(stranger, WarPoints.NONE);
                    manager.registerClan(CASTLE_ID, fighter.getClan());
                });

                withManagers(() -> {
                    try (MockedStatic<World> world = mockStatic(World.class)) {
                        world.when(World::getPlayers).thenReturn(List.of(fighter, stranger));
                        reachTheUsualHour(Duration.ZERO);
                        passThrough(Duration.ofMinutes(2));
                    }
                });

                WorldLoopExtension.runInPass(() -> {
                    assertThat(WarPoints.KEY.require(fighter).minutes()).isEqualTo(2);
                    assertThat(WarPoints.KEY.require(fighter).territoryId()).isEqualTo(80 + CASTLE_ID);
                    assertThat(WarPoints.KEY.require(stranger)).isEqualTo(WarPoints.NONE);
                });
            }

            private void setLength(Duration length) {
                final TerritoryWarSettings.Badges badges =
                        Setting.of(TerritoryWarSettings.class).get().badges();
                ReflectionTestUtils.setField(
                        manager, "settings", new TerritoryWarSettings(length, false, false, true, badges));
            }

            @ParameterizedTest(name = "steps {0} ms late, beginning moved by {1} ms")
            @CsvSource({"40, 0", "0, 1"})
            void startTask_shouldTellEachStepOnce_whenItComesAMomentLateOrEarly(long late, int moved) {
                setLength(Duration.ofHours(1));

                listening(() -> {
                    reachTheUsualHour(Duration.ZERO);
                    WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                    WorldLoopExtension.runInPass(() -> manager.twStart.add(Calendar.MILLISECOND, moved));
                    for (int seconds : List.of(2999, 300, 290)) {
                        WorldLoopExtension.passAfter(Duration.ofSeconds(seconds).plusMillis(late));
                        WorldLoopExtension.passAfter(Duration.ofMillis(1));
                    }
                });

                final ArgumentCaptor<MessageShown> announced = ArgumentCaptor.forClass(MessageShown.class);
                verify(manager, atLeastOnce()).announceToParticipants(announced.capture(), anyInt(), anyInt());
                assertThat(announced.getAllValues())
                        .containsExactly(
                                announcement(MessageKey.THE_TERRITORY_WAR_WILL_END_IN_S1_MINUTE_S, 60),
                                announcement(MessageKey.THE_TERRITORY_WAR_WILL_END_IN_S1_MINUTE_S, 10),
                                announcement(MessageKey.THE_TERRITORY_WAR_WILL_END_IN_S1_MINUTE_S, 5),
                                announcement(MessageKey.S1_SECOND_S_TO_THE_END_OF_TERRITORY_WAR, 10));
            }

            @Test
            void takeUp_shouldSayTheMinutesThatAreLeft_whenTheWarGoesOn() {
                goDownInTheWarOf(now().minus(LENGTH.minusMinutes(83)));

                listening(() -> {
                    WorldLoopExtension.runInPass(manager::takeUp);
                    WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                    WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                });

                verifyAnnounced(MessageKey.THE_TERRITORY_WAR_WILL_END_IN_S1_MINUTE_S, 83);
            }

            private void verifyAnnounced(MessageKey message, int number) {
                verify(manager).announceToParticipants(announcement(message, number), 0, 0);
            }

            private static MessageShown announcement(MessageKey message, int number) {
                return MessageShown.of(message, new MessageParam.Numeric(number));
            }

            @Test
            void planWar_shouldSetTheDateOfTheNextWar_whenOneRuns() {
                listening(() -> {
                    final Instant hour = reachTheUsualHour(Duration.ZERO);
                    final Instant next = hour.plus(Duration.ofDays(3));

                    WorldLoopExtension.runInPass(() -> {
                        manager.planWar(next.toEpochMilli());

                        assertThat(manager.getPlannedStart()).isEqualTo(next);
                        assertThat(manager.getTWStartTimeInMillis()).isEqualTo(hour.toEpochMilli());
                        assertThat(manager.warRows())
                                .containsExactly(
                                        new TerritoryWar(hour, Course.UNDER_WAY),
                                        new TerritoryWar(next, Course.PLANNED));
                    });
                    passThrough(LENGTH.minus(STEP));
                    assertThat(isWarOn()).isTrue();

                    passThrough(STEP);
                    assertThat(isWarOn()).isFalse();
                    assertThat(WorldLoopExtension.callInPass(manager::getTWStartTimeInMillis))
                            .isEqualTo(next.toEpochMilli());
                });
            }

            @Test
            void takeUp_shouldGoOnWithTheWarUntilItsHour_whenOneCastleIsLeft() {
                final Duration played = Duration.ofHours(1);
                goDownInTheWarOf(now().minus(played));
                WorldLoopExtension.runInPass(() -> dissolveOwner(OTHER_CASTLE_ID));

                listening(() -> {
                    WorldLoopExtension.runInPass(manager::takeUp);
                    passThrough(LENGTH.minus(played).minus(STEP));
                    assertThat(isWarOn()).isTrue();
                    WorldLoopExtension.runInPass(() -> assertZones(CASTLE_ID, true, manager));

                    passThrough(STEP);
                    assertThat(isWarOn()).isFalse();
                });

                assertThat(told)
                        .startsWith(MessageKey.TERRITORY_WAR_HAS_BEGUN)
                        .endsWith(MessageKey.TERRITORY_WAR_HAS_ENDED);
            }

            @Test
            void takeUp_shouldLeaveTheGatesOfACastleThatLostItsOwnerWhole_whenTheyHadFallenInTheWar() {
                final Door gateAtWar = gateOf(CASTLE_ID, 1);
                final Door gateWithoutOwner = gateOf(OTHER_CASTLE_ID, 2);
                goDownInTheWarOf(
                        now().minus(Duration.ofHours(1)), List.of(new TerritoryWarRuin(1), new TerritoryWarRuin(2)));
                WorldLoopExtension.runInPass(() -> {
                    ReflectionTestUtils.setField(manager.getTerritory(OTHER_CASTLE_ID), "catapultDestroyed", true);
                    dissolveOwner(OTHER_CASTLE_ID);
                });

                listening(() -> {
                    try (MockedStatic<Doors> doors = mockStatic(Doors.class)) {
                        WorldLoopExtension.runInPass(manager::takeUp);
                        passThrough(STEP);

                        assertThat(isWarOn()).isTrue();
                        verify(gateAtWar).destroy();
                        verify(gateWithoutOwner, never()).destroy();
                        doors.verify(() -> Doors.open(gateWithoutOwner), never());
                    }
                });
            }

            @Test
            void takeUp_shouldPlanTheNextWar_whenThePlannedOneIsOverBeforeItCouldBegin() {
                final Instant now = now();
                ReflectionTestUtils.setField(
                        manager, "nextWar", now.minus(LENGTH).plus(HALF_A_SECOND));

                listening(() -> {
                    WorldLoopExtension.runInPass(() -> {
                        manager.registerClan(CASTLE_WITHOUT_OWNER_ID, mock(Clan.class));
                        manager.takeUp();
                    });
                    WorldLoopExtension.passAfter(Duration.ofSeconds(1));

                    WorldLoopExtension.runInPass(() -> {
                        assertThat(manager.isTWInProgress()).isFalse();
                        assertThat(manager.getRegisteredClans(CASTLE_WITHOUT_OWNER_ID))
                                .isEmpty();
                        assertThat(manager.getPlannedStart()).isAfter(now);
                    });
                });

                assertThat(told).isEmpty();
            }

            @Test
            void takeUp_shouldEndTheWarTheServerWentDownIn_whenItIsOverBeforeItCouldGoOn() {
                final Instant now = now();
                goDownInTheWarOf(now.minus(LENGTH).plus(HALF_A_SECOND));

                listening(() -> {
                    WorldLoopExtension.runInPass(manager::takeUp);
                    WorldLoopExtension.passAfter(Duration.ofSeconds(1));

                    WorldLoopExtension.runInPass(() -> {
                        assertThat(manager.isTWInProgress()).isFalse();
                        assertThat(manager.warRows())
                                .extracting(TerritoryWar::course)
                                .containsExactly(Course.OVER, Course.PLANNED);
                        assertThat(manager.getPlannedStart()).isAfter(now);
                    });
                });

                assertThat(told).containsExactly(MessageKey.TERRITORY_WAR_HAS_ENDED);
            }

            @ParameterizedTest(name = "steps {0} ms late, beginning moved by {1} ms")
            @CsvSource({"40, 0", "0, 1"})
            void startTask_shouldTellEachStepToTheBeginningOnce_whenItComesAMomentLateOrEarly(long late, int moved) {
                final List<Boolean> open = new ArrayList<>();

                listening(() -> {
                    WorldLoopExtension.runInPass(() -> manager.planWar(
                            ClockBridge.wallMillis() + Duration.ofHours(3).toMillis()));
                    WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                    for (int seconds : List.of(3599, 6000, 600, 300, 240, 60)) {
                        WorldLoopExtension.runInPass(() -> manager.twStart.add(Calendar.MILLISECOND, moved));
                        WorldLoopExtension.passAfter(Duration.ofSeconds(seconds).plusMillis(late));
                        WorldLoopExtension.passAfter(Duration.ofMillis(1));
                        open.add(WorldLoopExtension.callInPass(manager::isTWChannelOpen));
                    }
                });

                assertThat(told)
                        .containsExactly(
                                MessageKey.THE_TERRITORY_WAR_REQUEST_PERIOD_HAS_ENDED,
                                MessageKey
                                        .THE_TERRITORY_WAR_WILL_BEGIN_IN_20_MINUTES_TERRITORY_RELATED_FUNCTIONS_I_E_BATTLEFIELD_CHANNEL_DISGUISE_SCROLLS_TRANSFORMATIONS_ETC_CAN_NOW_BE_USED,
                                MessageKey.THE_TERRITORY_WAR_BEGINS_IN_10_MINUTES,
                                MessageKey.THE_TERRITORY_WAR_BEGINS_IN_5_MINUTES,
                                MessageKey.THE_TERRITORY_WAR_BEGINS_IN_1_MINUTE,
                                MessageKey.TERRITORY_WAR_HAS_BEGUN);
                assertThat(open).containsExactly(false, true, true, true, true, true);
            }

            @Test
            void startTask_shouldPlanTheNextWarASecondLater_whenTheLastStepOfOneWithASingleOwnerComesEarly() {
                WorldLoopExtension.runInPass(() -> dissolveOwner(OTHER_CASTLE_ID));

                listening(() -> {
                    final Instant hour = reachTheUsualHour(Duration.ofSeconds(-1));
                    WorldLoopExtension.runInPass(() -> manager.twStart.add(Calendar.MILLISECOND, 1));
                    ReflectionTestUtils.setField(manager, "nextWar", hour.plusMillis(1));

                    WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                    assertThat(isWarOn()).isFalse();

                    WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                    assertThat(isWarOn()).isFalse();
                    assertThat(WorldLoopExtension.callInPass(manager::getPlannedStart))
                            .isEqualTo(hour.plus(Duration.ofDays(14)));
                });

                assertThat(told).containsExactly(MessageKey.THE_TERRITORY_WAR_BEGINS_IN_1_MINUTE);
            }
        }
    }

    private void openTheChannel() {
        ReflectionTestUtils.setField(manager, "fighting", ReflectionTestUtils.getField(manager, "registered"));
    }

    @Nested
    class Fighters {
        private final Clan owners = mock(Clan.class);
        private final Clan registered = mock(Clan.class);
        private final Player lord = fighter(1, owners);
        private final Player member = fighter(2, registered);
        private final Player mercenary = fighter(3, null);

        @BeforeEach
        void register() {
            when(owners.getCastleId()).thenReturn(CASTLE_ID);
            when(owners.getOnlineMembers(0)).thenReturn(List.of(lord));
            when(registered.getOnlineMembers(0)).thenReturn(List.of(member));
            WorldLoopExtension.runInPass(() -> {
                territoryWithPlacesForWards(CASTLE_ID).setOwnerClan(owners);
                manager.registerClan(CASTLE_ID + 1, registered);
                manager.registerMerc(CASTLE_ID + 1, mercenary);
                World.addObject(mercenary);
                openTheChannel();
            });
        }

        @AfterEach
        void forget() {
            WorldLoopExtension.runInPass(() -> World.removeObject(mercenary));
        }

        private List<Player> fighters() {
            return WorldLoopExtension.callInPass(manager::fighters);
        }

        @Test
        void fighters_shouldBeTheClansWithACastle_theRegisteredClans_andTheMercenaries() {
            assertThat(fighters()).containsExactlyInAnyOrder(lord, member, mercenary);
        }

        @Test
        void fighters_shouldNameAMercenaryOnce_whoseClanHasACastle() {
            when(mercenary.getClan()).thenReturn(owners);
            when(owners.getOnlineMembers(0)).thenReturn(List.of(lord, mercenary));

            assertThat(fighters()).containsExactlyInAnyOrder(lord, member, mercenary);
        }

        @Test
        void fighters_shouldLeaveOutWhoIsBelowLevel40() {
            when(member.getLevel()).thenReturn(39);

            assertThat(fighters()).containsExactlyInAnyOrder(lord, mercenary);
        }
    }

    @Nested
    class GivePoint {
        private static final Instant WAR = Instant.parse("2026-01-03T20:00:00Z");

        private static Stream<Arguments> kinds() {
            final WarPoints none = WarPoints.builder()
                    .warStartedAt(WAR)
                    .territoryId(80 + CASTLE_ID)
                    .build();
            return Stream.of(
                    arguments(
                            WarPoint.PLAYER_KILL,
                            none.toBuilder().playerKills(1).build()),
                    arguments(WarPoint.QUEST, none.toBuilder().quests(1).build()),
                    arguments(WarPoint.NPC_KILL, none.toBuilder().npcKills(1).build()),
                    arguments(
                            WarPoint.CATAPULT_KILL,
                            none.toBuilder().catapultKills(1).build()),
                    arguments(WarPoint.WARD, none.toBuilder().wards(1).build()),
                    arguments(
                            WarPoint.MINUTE_IN_THE_GAME,
                            none.toBuilder().minutes(1).build()));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("kinds")
        void givePoint_shouldCountOneOfItsKind_forTheTerritoryOfThePlayer(WarPoint kind, WarPoints expected) {
            final Player fighter = fighter(1, mock(Clan.class));
            ReflectionTestUtils.setField(manager, "lastWar", WAR);

            final WarPoints actual = WorldLoopExtension.callInPass(() -> {
                WarPoints.KEY.attach(fighter, WarPoints.NONE);
                manager.registerClan(CASTLE_ID, fighter.getClan());
                openTheChannel();
                manager.givePoint(fighter, kind);
                return WarPoints.KEY.require(fighter);
            });

            assertThat(actual).isEqualTo(expected);
        }
    }

    @Nested
    class AWardIsTaken {
        @ParameterizedTest(name = "of the territory {0} after the own: {1}")
        @CsvSource({"0, 0", "1, 1"})
        void activate_shouldGiveAPoint_forAWardOfAnotherTerritory(int away, int points) {
            final Player carrier = fighter(1, mock(Clan.class));
            when(carrier.getInventory()).thenReturn(mock(PlayerInventory.class));
            final int wardId = 80 + CASTLE_ID + away;
            final TerritoryWard ward =
                    new TerritoryWard(wardId, 0, 0, 0, 0, wardId + 13_479, CASTLE_ID + away, mock(Npc.class));
            ReflectionTestUtils.setField(manager, "lastWar", now());

            try (MockedStatic<CombatFlags> _ = mockStatic(CombatFlags.class)) {
                WorldLoopExtension.runInPass(() -> {
                    WarPoints.KEY.attach(carrier, WarPoints.NONE);
                    manager.registerClan(CASTLE_ID, carrier.getClan());
                    openTheChannel();

                    assertThat(ward.activate(carrier, mock(Item.class))).isTrue();

                    assertThat(WarPoints.KEY.require(carrier).wards()).isEqualTo(points);
                });
            }
        }
    }

    @Nested
    class CountFallen {
        private static final int OWN = 80 + CASTLE_ID;

        private final Player killer = fighter(1, mock(Clan.class));

        private int countAfterTheFallOfOneOf(int territory) {
            return WorldLoopExtension.callInPass(() -> {
                final Territory own = territoryWithPlacesForWards(CASTLE_ID);
                territoryWithPlacesForWards(CASTLE_ID + 1);
                openTheChannel();
                manager.countFallen(killer, mock(Npc.class), territory);
                return own.getQuestDone()[0];
            });
        }

        @ParameterizedTest(name = "an NPC of territory {0}: {1}")
        @CsvSource({OWN + ", 0", (OWN + 1) + ", 1"})
        void countFallen_shouldCountThoseOfOtherTerritories(int territory, int expected) {
            WorldLoopExtension.runInPass(() -> manager.registerClan(CASTLE_ID, killer.getClan()));

            assertThat(countAfterTheFallOfOneOf(territory)).isEqualTo(expected);
        }

        @Test
        void countFallen_shouldCountForNobody_whenTheKillerDoesNotFight() {
            assertThat(countAfterTheFallOfOneOf(OWN + 1)).isZero();
        }
    }

    @Nested
    class AnnounceToParticipants {
        private static final MessageShown LINE = MessageShown.of(MessageKey.TERRITORY_WAR_HAS_BEGUN);

        private final ClientPort port = mock(ClientPort.class);
        private final Player first = fighter(1, null);
        private final Player second = fighter(2, null);

        @BeforeEach
        void register() {
            doCallRealMethod().when(port).emitShared(any());
            when(first.getPort()).thenReturn(port);
            when(second.getPort()).thenReturn(port);
            final Clan clan = mock(Clan.class);
            when(clan.getOnlineMembers(0)).thenReturn(List.of(first, second));
            when(first.getClan()).thenReturn(clan);
            when(second.getClan()).thenReturn(clan);
            WorldLoopExtension.runInPass(() -> {
                manager.registerClan(CASTLE_ID, clan);
                openTheChannel();
            });
        }

        /** The whole clan reads the line. */
        @Test
        void announceToParticipants_shouldGiveTheExperience_toWhoMayFight() {
            when(second.getLevel()).thenReturn(39);

            WorldLoopExtension.runInPass(() -> manager.announceToParticipants(LINE, 135_000, 13_500));

            verify(port, times(2)).emit(LINE);
            verify(first).addExpAndSp(135_000, 13_500);
            verify(second, never()).addExpAndSp(anyDouble(), anyDouble());
        }

        @Test
        void announceToParticipants_shouldTellAndRewardEachOnce_inWhateverWayTheyTakePart() {
            final Clan clan = first.getClan();
            WorldLoopExtension.runInPass(
                    () -> territoryWithPlacesForWards(CASTLE_ID).setOwnerClan(clan));

            WorldLoopExtension.runInPass(() -> manager.announceToParticipants(LINE, 135_000, 13_500));

            verify(port, times(2)).emit(LINE);
            verify(first).addExpAndSp(135_000, 13_500);
            verify(second).addExpAndSp(135_000, 13_500);
        }

        @Test
        void announceToParticipants_shouldTellAllAtOnce_andGiveTheExperienceInTurns() {
            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> manager.announceToParticipants(LINE, 135_000, 13_500));

                verify(port, times(2)).emit(LINE);
                verify(first, never()).addExpAndSp(anyDouble(), anyDouble());
                verify(second, never()).addExpAndSp(anyDouble(), anyDouble());

                WorldLoopExtension.runInPass(() -> MassWork.finish(first));
                verify(first).addExpAndSp(135_000, 13_500);
                verify(second, never()).addExpAndSp(anyDouble(), anyDouble());

                others.end();
            }

            verify(first).addExpAndSp(135_000, 13_500);
            verify(second).addExpAndSp(135_000, 13_500);
        }

        @Test
        void announceToParticipants_shouldOnlyTell_whenThereIsNothingToGive() {
            WorldLoopExtension.runInPass(() -> manager.announceToParticipants(LINE, 0, 0));

            verify(port, times(2)).emit(LINE);
            verify(first, never()).addExpAndSp(anyDouble(), anyDouble());
        }
    }

    @Nested
    class BringWardHome {
        private static final int OTHER_CASTLE_ID = CASTLE_ID + 1;
        private static final int CARRIER = 1;
        private static final int OWN_WARD = 80 + CASTLE_ID;
        private static final int OTHER_WARD = 80 + OTHER_CASTLE_ID;

        private final Player carrier = fighter(CARRIER, mock(Clan.class));
        private final SiegeFlag outpost = mock(SiegeFlag.class);
        private final CastleManager castles = mock(CastleManager.class);
        private final Npc atItsPlace = mock(Npc.class);
        private final Npc broughtHome = mock(Npc.class);
        private Territory own;
        private Territory other;

        @BeforeEach
        void carryAWardInTheWar() {
            manager = spy(manager);
            manager.twInProgress = true;
            doReturn(broughtHome).when(manager).spawnNPC(anyInt(), any());
            when(castles.getCastleById(anyInt())).thenReturn(mock(Castle.class));
            WorldLoopExtension.runInPass(() -> {
                own = territoryWithPlacesForWards(CASTLE_ID);
                own.setHQ(outpost);
                other = territoryWithPlacesForWards(OTHER_CASTLE_ID);
                standsAtItsPlace(own, OWN_WARD);
                standsAtItsPlace(other, OTHER_WARD);
                manager.registerClan(CASTLE_ID, carrier.getClan());
                openTheChannel();
            });
        }

        private void standsAtItsPlace(Territory territory, int wardId) {
            final Npc taken = mock(Npc.class);
            final Spawn spawn = mock(Spawn.class);
            when(taken.getSpawn()).thenReturn(spawn);
            when(spawn.doSpawn(false)).thenReturn(atItsPlace);
            territory.getOwnedWard()[0].id = wardId;
            territory.getOwnedWard()[0].setNPC(taken);
        }

        private TerritoryWard carried(int wardId) {
            final TerritoryWard ward = mock(TerritoryWard.class);
            when(ward.getPlayerId()).thenReturn(CARRIER);
            when(ward.getTerritoryId()).thenReturn(wardId);
            when(ward.getOwnerCastleId()).thenReturn(wardId - 80);
            ((Set<TerritoryWard>) ReflectionTestUtils.getField(manager, "allTerritoryWards")).add(ward);
            return ward;
        }

        private void bringItTo(Npc npc) {
            try (MockedStatic<CastleManager> castleManager = mockStatic(CastleManager.class)) {
                castleManager.when(CastleManager::getInstance).thenReturn(castles);
                WorldLoopExtension.runInPass(() -> manager.bringWardHome(carrier, npc));
            }
        }

        private void nothingHasMoved(TerritoryWard ward) {
            verify(ward, never()).unSpawnMe();
            WorldLoopExtension.runInPass(() -> {
                assertThat(own.getOwnedWardIds()).containsExactly(OWN_WARD);
                assertThat(other.getOwnedWardIds()).containsExactly(OTHER_WARD);
                assertThat(own.getQuestDone()[1]).isZero();
            });
        }

        @Test
        void bringWardHome_shouldSayThatTheOutpostIsNoTarget_whenTheCarrierFightsForNobodyByNow() {
            final TerritoryWard ward = carried(OTHER_WARD);
            when(carrier.getClan()).thenReturn(null);

            bringItTo(outpost);

            verify(carrier).tell(MessageKey.INVALID_TARGET);
            nothingHasMoved(ward);
        }

        @Test
        void bringWardHome_shouldDoNothing_atTheOutpostOfAnotherTerritory() {
            final TerritoryWard ward = carried(OTHER_WARD);

            bringItTo(mock(SiegeFlag.class));

            verify(carrier, never()).tell(any(MessageKey.class));
            nothingHasMoved(ward);
        }

        @Test
        void bringWardHome_shouldDoNothing_whenThePlayerCarriesNoWard() {
            final TerritoryWard ofAnother = carried(OTHER_WARD);
            when(ofAnother.getPlayerId()).thenReturn(7);

            bringItTo(outpost);

            nothingHasMoved(ofAnother);
        }

        @Test
        void bringWardHome_shouldPutAWardOfTheOwnTerritoryBackToItsPlace() {
            final TerritoryWard ward = carried(OWN_WARD);

            bringItTo(outpost);

            verify(ward).unSpawnMe();
            verify(ward).setNpc(atItsPlace);
            WorldLoopExtension.runInPass(() -> {
                assertThat(own.getOwnedWard()[0].getNpc()).isSameAs(atItsPlace);
                assertThat(own.getQuestDone()[1]).as("captured wards").isZero();
            });
            verify(manager, never()).announceToParticipants(any(), anyInt(), anyInt());
        }

        @Test
        void bringWardHome_shouldCaptureAWardOfAnotherTerritory() {
            final TerritoryWard ward = carried(OTHER_WARD);

            bringItTo(outpost);

            final InOrder order = inOrder(ward);
            order.verify(ward).unSpawnMe();
            order.verify(ward).setNpc(broughtHome);
            order.verify(ward).setOwnerCastleId(CASTLE_ID);
            WorldLoopExtension.runInPass(() -> {
                assertThat(own.getOwnedWardIds()).containsExactly(OWN_WARD, OTHER_WARD);
                assertThat(other.getOwnedWardIds()).isEmpty();
                assertThat(own.getQuestDone()[1]).as("captured wards").isEqualTo(1);
            });
            verify(manager).announceToParticipants(any(), eq(135_000), eq(13_500));
        }
    }

    @Nested
    class IsEnemyField {
        private static final int OTHER_CASTLE_ID = CASTLE_ID + 1;
        private static final int FORT_ID = 104;

        private final Player member = fighter(1, mock(Clan.class));

        @ParameterizedTest(name = "a war: {0}, registered: {1}, at {2}")
        @CsvSource({
            "true, true, " + OTHER_CASTLE_ID + ", true",
            "true, true, " + CASTLE_ID + ", false",
            "true, true, " + FORT_ID + ", false",
            "true, false, " + OTHER_CASTLE_ID + ", false",
            "false, true, " + OTHER_CASTLE_ID + ", false"
        })
        void isEnemyField_shouldBeThatOfAnotherTerritory_forWhoFightsInAWar(
                boolean isWar, boolean registered, int residenceId, boolean expected) {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                territoryWithPlacesForWards(CASTLE_ID).fortId = FORT_ID;
                if (registered) {
                    manager.registerClan(CASTLE_ID, member.getClan());
                }
                openTheChannel();
                manager.twInProgress = isWar;
                return manager.isEnemyField(member, residenceId);
            });

            assertThat(actual).isEqualTo(expected);
        }
    }

    @Nested
    class GetRegisteredTerritoryId {
        private final Clan clan = mock(Clan.class);
        private final Player member = fighter(1, clan);
        private final Player mercenary = fighter(2, null);

        private void register() {
            manager.registerClan(CASTLE_ID, clan);
            manager.registerMerc(CASTLE_ID + 1, mercenary);
        }

        @Test
        void getRegisteredTerritoryId_shouldAnswerOnlyWhileTheChannelIsOpen() {
            WorldLoopExtension.runInPass(() -> {
                register();
                assertThat(manager.getRegisteredTerritoryId(member)).isZero();

                openTheChannel();
                assertThat(manager.getRegisteredTerritoryId(member)).isEqualTo(80 + CASTLE_ID);
                assertThat(manager.getRegisteredTerritoryId(mercenary)).isEqualTo(81 + CASTLE_ID);
                assertThat(manager.isAllyField(member, CASTLE_ID)).isTrue();
                assertThat(manager.isAllyField(mercenary, CASTLE_ID)).isFalse();
            });
        }

        @Test
        void getRegisteredTerritoryId_shouldBeOfTheOwnersOfACastle_withoutARegistration() {
            when(clan.getCastleId()).thenReturn(CASTLE_ID + 2);

            WorldLoopExtension.runInPass(() -> {
                openTheChannel();
                assertThat(manager.getRegisteredTerritoryId(member)).isEqualTo(82 + CASTLE_ID);
            });
        }

        @Test
        void getRegisteredTerritoryId_shouldBeZero_beforeTheSecondClassTransfer() {
            when(member.getPlayerClass()).thenReturn(PlayerClass.WARRIOR);

            WorldLoopExtension.runInPass(() -> {
                register();
                openTheChannel();
                assertThat(manager.getRegisteredTerritoryId(member)).isZero();
            });
        }

        @Test
        void getRegisteredTerritoryId_shouldFollowTheClan_whenAPlayerJoinsAndLeaves() {
            final Player newcomer = fighter(3, null);

            WorldLoopExtension.runInPass(() -> {
                register();
                openTheChannel();
                assertThat(manager.getRegisteredTerritoryId(newcomer)).isZero();
                when(newcomer.getClan()).thenReturn(clan);
                assertThat(manager.getRegisteredTerritoryId(newcomer)).isEqualTo(80 + CASTLE_ID);
                when(newcomer.getClan()).thenReturn(null);
                assertThat(manager.getRegisteredTerritoryId(newcomer)).isZero();
            });
        }

        @Test
        void getRegisteredTerritoryId_shouldStayUntilTheChannelCloses_whenOthersRegisterForTheNextWar() {
            final Clan next = mock(Clan.class);

            try (MockedStatic<CastleManager> castles = mockStatic(CastleManager.class)) {
                castles.when(CastleManager::getInstance).thenReturn(mock(CastleManager.class));
                WorldLoopExtension.runInPass(() -> {
                    register();
                    openTheChannel();
                    manager.endTerritoryWar();
                    manager.registerClan(CASTLE_ID, next);

                    assertThat(manager.getRegisteredTerritoryId(member)).isEqualTo(80 + CASTLE_ID);
                    assertThat(manager.getRegisteredTerritoryId(fighter(4, next)))
                            .isZero();
                    assertThat(manager.getRegisteredClans(CASTLE_ID)).containsExactly(next);
                });
            }
        }
    }

    @Nested
    class GetRegisteredClans {
        @Test
        void getRegisteredClans_shouldReturnACopy_whenAClanRegistersAfterwards() {
            final Clan first = mock(Clan.class);

            final List<Clan> actual = WorldLoopExtension.callInPass(() -> {
                manager.registerClan(CASTLE_ID, first);
                final List<Clan> clans = manager.getRegisteredClans(CASTLE_ID);
                manager.registerClan(CASTLE_ID, mock(Clan.class));
                return clans;
            });

            assertThat(actual).containsExactly(first);
        }

        @Test
        void getRegisteredClans_shouldBeReadOnly() {
            final Clan clan = mock(Clan.class);

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> {
                        manager.registerClan(CASTLE_ID, clan);
                        manager.getRegisteredClans(CASTLE_ID).remove(clan);
                    }))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void getRegisteredClans_shouldBeEmpty_whenNoClanRegistered() {
            final List<Clan> actual = WorldLoopExtension.callInPass(() -> manager.getRegisteredClans(CASTLE_ID));

            assertThat(actual).isEmpty();
        }
    }
}
