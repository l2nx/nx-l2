/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.FortSpawn;
import app.l2nx.highfive.data.holders.FortTemplate;
import app.l2nx.highfive.data.holders.SpawnPoint;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.FortData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.data.xml.StaticObjectData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.StaticObject;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import app.l2nx.highfive.repository.residence.model.FortFunctionRow;
import app.l2nx.highfive.repository.residence.model.FortState;
import app.l2nx.highfive.taskmanagers.RespawnTaskManager;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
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
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class FortTest {
    private static final int FORT_ID = 101;
    private static final String FORT_NAME = "Shanty";
    private static final UUID UNLOADED_CLAN = EntityIds.next();
    private static final int CONTRACTED_CASTLE = 1;
    private static final int SUPPLY_LEVEL = 5;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));

    private MockedStatic<SkillTreeData> skillTreeData;
    private MockedStatic<FortData> fortData;
    private MockedStatic<StaticObjectData> staticObjectData;
    private MockedStatic<ZoneManager> zoneManager;
    private MockedStatic<ClanTable> clanTable;

    @BeforeEach
    void bindSingletons() {
        new IdManager(registry);

        final SkillTreeData skillTree = mock(SkillTreeData.class);
        when(skillTree.getAvailableResidentialSkills(anyInt())).thenReturn(List.of());
        skillTreeData = mockStatic(SkillTreeData.class);
        skillTreeData.when(SkillTreeData::getInstance).thenReturn(skillTree);

        final FortData forts = mock(FortData.class);
        when(forts.getFort(FORT_ID))
                .thenReturn(FortTemplate.builder().id(FORT_ID).name(FORT_NAME).build());
        fortData = mockStatic(FortData.class);
        fortData.when(FortData::getInstance).thenReturn(forts);

        final StaticObject flagPole = mock(StaticObject.class);
        when(flagPole.getType()).thenReturn(3);
        when(flagPole.getName()).thenReturn(FORT_NAME + " Flagpole");
        final StaticObjectData staticObjects = mock(StaticObjectData.class);
        when(staticObjects.getStaticObjects()).thenReturn(List.of(flagPole));
        staticObjectData = mockStatic(StaticObjectData.class);
        staticObjectData.when(StaticObjectData::getInstance).thenReturn(staticObjects);

        final ZoneManager zones = mock(ZoneManager.class);
        zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);

        clanTable = mockStatic(ClanTable.class);
        clanTable.when(ClanTable::getInstance).thenReturn(mock(ClanTable.class));
    }

    @AfterEach
    void releaseSingletons() {
        clanTable.close();
        zoneManager.close();
        staticObjectData.close();
        fortData.close();
        skillTreeData.close();
    }

    private static StoredFort stored(UUID ownerClanId, List<FortFunctionRow> functions) {
        return StoredFort.builder()
                .state(FortState.builder()
                        .fortId(FORT_ID)
                        .ownerClanId(ownerClanId)
                        .ownedSince(ClockBridgeExtension.WALL_START.minusSeconds(3_600))
                        .contractState(2)
                        .contractedCastleId(CONTRACTED_CASTLE)
                        .supplyLevel(SUPPLY_LEVEL)
                        .build())
                .functions(functions)
                .build();
    }

    private static Fort unowned() {
        return new Fort(FORT_ID, stored(null, List.of()));
    }

    @Nested
    class Ambassadors {
        @Test
        void getCastleIdByAmbassador_shouldBeMinusOne_whenTheNpcIsNoEnvoy() {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final Fort fort = unowned();
                return Arrays.asList(fort.getCastleIdByAmbassador(1), fort.isBorderFortress());
            });

            assertThat(actual).containsExactly(-1, false);
        }
    }

    /** A script sends an envoy away when the fortress has answered, or when its castle has no lord. */
    @Nested
    class Garrison {
        private static final int ENVOY = 36_393;
        private static final int COMMANDER = 36_100;

        private final List<MockedStatic<?>> statics = new ArrayList<>();
        private Fort fort;

        @BeforeEach
        void build() {
            final FortTemplate places = FortTemplate.builder()
                    .id(FORT_ID)
                    .name(FORT_NAME)
                    .spawn(FortSpawn.builder()
                            .type(3)
                            .npcId(ENVOY)
                            .spawnPoint(new SpawnPoint(-52_680, 156_525, -2_051, 30_000))
                            .castleId(CONTRACTED_CASTLE)
                            .build())
                    .spawn(FortSpawn.builder()
                            .type(1)
                            .npcId(COMMANDER)
                            .spawnPoint(new SpawnPoint(-52_700, 156_500, -2_051, 0))
                            .build())
                    .build();
            when(FortData.getInstance().getFort(FORT_ID)).thenReturn(places);
            when(ZoneManager.getInstance().getRegion(any())).thenReturn(mock(ZoneRegion.class));
            final NpcData npcs = mock(NpcData.class);
            when(npcs.getTemplate(anyInt())).thenAnswer(call -> template(call.getArgument(0)));
            open(NpcData.class).when(NpcData::getInstance).thenReturn(npcs);
            open(WalkingManager.class).when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
            open(RaidBossSpawnManager.class)
                    .when(RaidBossSpawnManager::getInstance)
                    .thenReturn(mock(RaidBossSpawnManager.class));
            final RespawnTaskManager respawns = mock(RespawnTaskManager.class);
            doAnswer(call -> respawnAt(call.getArgument(0), call.getArgument(1)))
                    .when(respawns)
                    .add(any(), anyLong());
            open(RespawnTaskManager.class).when(RespawnTaskManager::getInstance).thenReturn(respawns);

            fort = WorldLoopExtension.callInPass(FortTest::unowned);
        }

        @AfterEach
        void close() {
            WorldLoopExtension.runInPass(() -> World.getVisibleObjects().forEach(World::removeObject));
            statics.forEach(MockedStatic::close);
        }

        private <T> MockedStatic<T> open(Class<T> type) {
            final MockedStatic<T> opened = mockStatic(type);
            statics.add(opened);
            return opened;
        }

        private static NpcTemplate template(int npcId) {
            final NpcTemplate template = new NpcTemplate(new StatSet(Map.of("id", npcId, "baseHpMax", 1_000)));
            template.setSkills(Map.of());
            template.setParameters(new StatSet());
            return template;
        }

        private static ScheduledFuture<?> respawnAt(Npc npc, long time) {
            return WorldPartition.loop()
                    .schedule(
                            () -> npc.getSpawn().respawnNpc(npc),
                            time - ClockBridge.gameMillis(),
                            TimeUnit.MILLISECONDS);
        }

        private static List<Npc> standing(int npcId) {
            return WorldLoopExtension.callInPass(() -> World.getVisibleObjects().stream()
                    .filter(Npc.class::isInstance)
                    .map(Npc.class::cast)
                    .filter(npc -> npc.getId() == npcId)
                    .toList());
        }

        private static void sendAway(int npcId) {
            final Npc npc = standing(npcId).getFirst();
            WorldLoopExtension.runInPass(npc::deleteMe);
        }

        private void capture() {
            WorldLoopExtension.runInPass(() -> {
                fort.setFortState(0, 0);
                fort.spawnSpecialEnvoys();
            });
        }

        private void decide() {
            WorldLoopExtension.runInPass(() -> fort.setFortState(1, CONTRACTED_CASTLE));
        }

        @Test
        void setFortState_shouldLetTheEnvoyGoForGood_whenTheFortressHasDecided() {
            capture();
            assertThat(standing(ENVOY)).hasSize(1);

            decide();
            sendAway(ENVOY);
            WorldLoopExtension.passAfter(Duration.ofMinutes(2));

            assertThat(standing(ENVOY)).isEmpty();
        }

        @Test
        void envoy_shouldTryAgainEachMinute_whileTheFortressIsUndecided() {
            capture();

            for (int visit = 0; visit < 2; visit++) {
                sendAway(ENVOY);
                assertThat(standing(ENVOY)).isEmpty();
                WorldLoopExtension.passAfter(Duration.ofMinutes(1));
                assertThat(standing(ENVOY)).hasSize(1);
            }
        }

        @Test
        void spawnSpecialEnvoys_shouldBringNoSecondOne_whenTheFirstIsOnItsWay() {
            capture();
            sendAway(ENVOY);

            capture();
            WorldLoopExtension.passAfter(Duration.ofMinutes(2));

            assertThat(standing(ENVOY)).hasSize(1);
        }

        @Test
        void spawnSpecialEnvoys_shouldBringAnotherOne_inPlaceOfTheOneThatStands() {
            capture();
            final Npc former = standing(ENVOY).getFirst();

            capture();
            WorldLoopExtension.passAfter(Duration.ofMinutes(2));

            assertThat(standing(ENVOY)).hasSize(1).doesNotContain(former);
        }

        @Test
        void spawnSpecialEnvoys_shouldBringTheEnvoyAgain_whenTheLastOneHasLeftForGood() {
            capture();
            decide();
            sendAway(ENVOY);

            capture();

            assertThat(standing(ENVOY)).hasSize(1);
        }

        /** They stand since the start of the server. */
        @Test
        void spawnNpcCommanders_shouldBringOnlyWhoDoesNotStand() {
            WorldLoopExtension.runInPass(fort::spawnNpcCommanders);
            assertThat(standing(COMMANDER)).hasSize(1);

            WorldLoopExtension.runInPass(fort::despawnNpcCommanders);
            assertThat(standing(COMMANDER)).isEmpty();

            WorldLoopExtension.runInPass(fort::spawnNpcCommanders);
            assertThat(standing(COMMANDER)).hasSize(1);
        }

        @Test
        void commander_shouldComeBackAfterAMinute() {
            sendAway(COMMANDER);
            assertThat(standing(COMMANDER)).isEmpty();

            WorldLoopExtension.passAfter(Duration.ofMinutes(1));

            assertThat(standing(COMMANDER)).hasSize(1);
        }
    }

    @Nested
    class SiegeDate {
        @Test
        void getSiegeDate_shouldHandOutACopy() {
            final long siegeAt =
                    ClockBridgeExtension.WALL_START.plusSeconds(86_400).toEpochMilli();

            final long actual = WorldLoopExtension.callInPass(() -> {
                final Fort fort = unowned();
                fort.setSiegeDate(siegeAt);
                fort.getSiegeDate().setTimeInMillis(0);
                return fort.getSiegeDate().getTimeInMillis();
            });

            assertThat(actual).isEqualTo(siegeAt);
        }

        @Test
        void setSiegeDate_shouldReplaceTheDate() {
            final long siegeAt =
                    ClockBridgeExtension.WALL_START.plusSeconds(86_400).toEpochMilli();

            final long actual = WorldLoopExtension.callInPass(() -> {
                final Fort fort = unowned();
                fort.setSiegeDate(siegeAt);
                return fort.getSiegeDate().getTimeInMillis();
            });

            assertThat(actual).isEqualTo(siegeAt);
        }
    }

    @Nested
    class Load {
        @Test
        void construct_shouldStartUnownedWithoutContract_whenNoStateIsStored() {
            final StoredFort none = StoredFort.builder().functions(List.of()).build();

            final List<FortState> actual = WorldLoopExtension.callInPass(() -> new Fort(FORT_ID, none).stateRows());

            assertThat(actual)
                    .containsExactly(FortState.builder().fortId(FORT_ID).build());
        }

        @Test
        void construct_shouldLeaveFortWithoutOwner_whenOwnerClanIsNotLoaded() {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final Fort fort = new Fort(FORT_ID, stored(UNLOADED_CLAN, List.of()));
                return Arrays.asList(
                        fort.getOwnerClan(),
                        fort.getOwnedTime(),
                        fort.getFortState(),
                        fort.getContractedCastleId(),
                        fort.getSupplyLeveL());
            });

            assertThat(actual).containsExactly(null, 0, 0, 0, 0);
        }

        @Test
        void construct_shouldStoreTheClearedOwner_whenOwnerClanIsNotLoaded() {
            final FortFunctionRow teleport = FortFunctionRow.builder()
                    .id(new FortFunctionRow.Key(FORT_ID, Fort.FUNC_TELEPORT))
                    .functionLevel(1)
                    .rateMs(1)
                    .build();

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final Fort fort = new Fort(FORT_ID, stored(UNLOADED_CLAN, List.of(teleport)));
                return List.of(fort.stateRows(), fort.functionRows());
            });

            assertThat(actual)
                    .containsExactly(List.of(FortState.builder().fortId(FORT_ID).build()), List.of());
        }
    }

    @Nested
    class Functions {
        @Test
        void updateFunctions_shouldSaveTheFortWithTheFee() {
            try (HeldItems items = new HeldItems()) {
                final Player payer = items.player(80, 20, 1_000);

                final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                    items.hold(payer.getInventory(), items.adena(), 1_000);
                    final Fort residence = unowned();
                    residence.updateFunctions(payer, Fort.FUNC_TELEPORT, 1, 400, 86_400_000L, true);
                    return List.of(
                            WorldPartition.writeBehind()
                                    .isLinked(items.registry()
                                            .findId(payer.getObjectId())
                                            .orElseThrow()),
                            WorldPartition.writeBehind().isLinked(residence.getPersistentId()));
                });

                assertThat(actual).containsExactly(true, true);
            }
        }
    }
}
