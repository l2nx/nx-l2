/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.Setting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.TerritoryWarManager.Territory;
import app.l2nx.highfive.managers.TerritoryWarManager.TerritoryNPCSpawn;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.territory.TerritoryRegistrationRepository;
import app.l2nx.highfive.repository.territory.TerritoryStateRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarHeadquartersRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarRuinRepository;
import app.l2nx.highfive.repository.territory.model.TerritoryRegistrantType;
import app.l2nx.highfive.repository.territory.model.TerritoryRegistration;
import app.l2nx.highfive.script.GlobalVariablesManager;
import app.l2nx.highfive.territory.TerritoryWarSettings;
import app.l2nx.highfive.territory.WarPointsOfPlayers;
import app.l2nx.highfive.territory.model.WarPoints;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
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

    @Nested
    class NpcsOfATerritory {
        private static final int CAPTAIN = 36_481;
        private static final int GUARD_OF_THE_FORT = 36_511;
        private static final int GUARD_OF_THE_CASTLE = 36_521;

        private final List<Integer> standing = new ArrayList<>();
        private Territory territory;

        @BeforeEach
        void placeThem() {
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

        /** The catapult of a castle may fall while the guards of the fort still come. */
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
        private static final Instant WAR = WorldLoopExtension.WALL_START.minus(Duration.ofHours(1));
        private static final int TERRITORY = CASTLE_ID + 80;

        private final Player fighter = mock(Player.class);

        @BeforeEach
        void endAWar() {
            lastWarBeganAt(WAR);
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
                                .warStartedAt(WAR)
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
            // 7 for the time, 7 for the quest, 5 for the players, 3 for the NPCs, 4 for the catapults, 5 for the wards;
            // 10 at most for the NPCs of all and 2 for the wards of all.
            assertThat(reward()).containsExactly(TERRITORY, 7 + 7 + 5 + 3 + 4 + 5 + 10 + 2);
        }

        @Test
        void calcReward_shouldCountWhatWasDoneBefore_whenTheServerStartsAgainInTheMiddleOfAWar() {
            final int[] before = reward();
            ReflectionTestUtils.setField(
                    manager,
                    "interrupted",
                    InterruptedWar.builder()
                            .ruins(List.of())
                            .headquarters(List.of())
                            .build());

            WorldLoopExtension.runInPass(manager::takeUp);

            assertThat(WorldLoopExtension.callInPass(manager::getTWStartTimeInMillis))
                    .isEqualTo(WAR.toEpochMilli());
            assertThat(reward()).isEqualTo(before);
        }

        @Test
        void takeUp_shouldBeginLate_whenTheServerWasDownAtTheHourOfTheWar() {
            ReflectionTestUtils.setField(manager, "nextWar", WAR);

            WorldLoopExtension.runInPass(manager::takeUp);

            assertThat(WorldLoopExtension.callInPass(manager::getTWStartTimeInMillis))
                    .isEqualTo(WAR.toEpochMilli());
        }

        @Test
        void calcReward_shouldGiveNothing_forAnEarlierWar() {
            lastWarBeganAt(WAR.plus(Duration.ofDays(14)));

            assertThat(reward()).containsExactly(0, 0);
        }

        @Test
        void calcReward_shouldGiveNothing_twice() {
            WorldLoopExtension.runInPass(() -> WarPointsOfPlayers.take(fighter));

            assertThat(reward()).containsExactly(0, 0);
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
                    MockedStatic<FortManager> fortManager = mockStatic(FortManager.class);
                    MockedStatic<ScriptManager> scripts = mockStatic(ScriptManager.class);
                    MockedStatic<GlobalVariablesManager> variables = mockStatic(GlobalVariablesManager.class)) {
                castleManager.when(CastleManager::getInstance).thenReturn(castles);
                fortManager.when(FortManager::getInstance).thenReturn(forts);
                scripts.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
                variables.when(GlobalVariablesManager::getInstance).thenReturn(mock(GlobalVariablesManager.class));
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
    class GetRegisteredTerritoryId {
        private final Clan clan = mock(Clan.class);
        private final Player member = fighter(1, clan);
        private final Player mercenary = fighter(2, null);

        private static Player fighter(int objectId, Clan clan) {
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(objectId);
            when(player.getClan()).thenReturn(clan);
            when(player.getLevel()).thenReturn(85);
            when(player.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
            return player;
        }

        private void register() {
            manager.registerClan(CASTLE_ID, clan);
            manager.registerMerc(CASTLE_ID + 1, mercenary);
        }

        private void openTheChannel() {
            ReflectionTestUtils.setField(manager, "fighting", ReflectionTestUtils.getField(manager, "registered"));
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

            try (MockedStatic<ScriptManager> scripts = mockStatic(ScriptManager.class);
                    MockedStatic<CastleManager> castles = mockStatic(CastleManager.class);
                    MockedStatic<GlobalVariablesManager> variables = mockStatic(GlobalVariablesManager.class)) {
                scripts.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
                castles.when(CastleManager::getInstance).thenReturn(mock(CastleManager.class));
                variables.when(GlobalVariablesManager::getInstance).thenReturn(mock(GlobalVariablesManager.class));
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
