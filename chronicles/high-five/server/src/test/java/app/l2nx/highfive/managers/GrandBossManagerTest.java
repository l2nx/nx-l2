/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.holders.GrandBossSpawn;
import app.l2nx.highfive.data.xml.GrandBossData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.boss.GrandBossStateRepository;
import app.l2nx.highfive.repository.boss.GrandBossZoneCharacterRepository;
import app.l2nx.highfive.repository.boss.model.GrandBossState;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class GrandBossManagerTest {
    private static final int LISTED_BOSS_ID = 29001;
    private static final int UNLISTED_BOSS_ID = 99999;

    private MockedStatic<GrandBossData> bossData;
    private MockedStatic<NpcData> npcData;
    private GrandBossManager manager;

    @BeforeEach
    void loadManager() {
        final GrandBossData data = mock(GrandBossData.class);
        when(data.getBosses())
                .thenReturn(
                        List.of(GrandBossSpawn.builder().npcId(LISTED_BOSS_ID).build()));
        bossData = mockStatic(GrandBossData.class);
        bossData.when(GrandBossData::getInstance).thenReturn(data);

        final NpcData npcs = mock(NpcData.class);
        when(npcs.getTemplate(LISTED_BOSS_ID)).thenReturn(mock(NpcTemplate.class));
        npcData = mockStatic(NpcData.class);
        npcData.when(NpcData::getInstance).thenReturn(npcs);

        manager = new GrandBossManager(
                mock(GrandBossStateRepository.class),
                mock(GrandBossZoneCharacterRepository.class),
                mock(JdbcAggregateOperations.class));
        WorldLoopExtension.runInPass(manager::load);
    }

    @AfterEach
    void releaseStatics() {
        npcData.close();
        bossData.close();
    }

    @Nested
    class GetStatus {
        @Test
        void getStatus_shouldReturnZero_whenListedBossHasNoSavedState() {
            assertThat(WorldLoopExtension.callInPass(() -> manager.getStatus(LISTED_BOSS_ID)))
                    .isZero();
        }

        @Test
        void getStatus_shouldThrowNamingBossId_whenBossIsNotInGrandBosses() {
            assertThatThrownBy(() -> WorldLoopExtension.callInPass(() -> manager.getStatus(UNLISTED_BOSS_ID)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining(String.valueOf(UNLISTED_BOSS_ID))
                    .hasMessageContaining("GrandBosses.xml");
        }
    }

    @Nested
    class GetZones {
        @Test
        void getZones_shouldReturnACopy_whenAZoneIsAddedAfterwards() {
            final List<BossZone> actual = WorldLoopExtension.callInPass(() -> {
                final List<BossZone> zones = manager.getZones();
                manager.addZone(zone(12_007));
                return zones;
            });

            assertThat(actual).isEmpty();
        }

        @Test
        void getZones_shouldBeReadOnly() {
            assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                            () -> manager.getZones().add(zone(12_007))))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class StateRows {
        @Test
        void stateRows_shouldTakeTheLiveStateOfASpawnedBoss_whenItsStatusWasSet() {
            final GrandBoss boss = liveBoss();

            final List<GrandBossState> actual = WorldLoopExtension.callInPass(() -> {
                manager.setStatus(LISTED_BOSS_ID, 2);
                manager.addBoss(boss);
                return manager.stateRows();
            });

            assertThat(actual)
                    .containsExactly(GrandBossState.builder()
                            .npcId(LISTED_BOSS_ID)
                            .status(2)
                            .currentHp(100.0)
                            .currentMp(50.0)
                            .x(1)
                            .y(2)
                            .z(3)
                            .heading(4)
                            .build());
        }

        @Test
        void stateRows_shouldHoldNoRow_whenTheBossWasNeverStoredNorSet() {
            final GrandBoss boss = liveBoss();

            final List<GrandBossState> actual = WorldLoopExtension.callInPass(() -> {
                manager.addBoss(boss);
                return manager.stateRows();
            });

            assertThat(actual).isEmpty();
        }
    }

    @Nested
    class UpdateDb {
        @Test
        void updateDb_shouldKeepTheLiveStateInTheStatSet() {
            final GrandBoss boss = liveBoss();

            final StatSet actual = WorldLoopExtension.callInPass(() -> {
                manager.addBoss(boss);
                manager.updateDb(LISTED_BOSS_ID, false);
                return manager.getStatSet(LISTED_BOSS_ID);
            });

            assertThat(List.of(
                            actual.getDouble("currentHP"),
                            actual.getDouble("currentMP"),
                            actual.getInt("loc_x"),
                            actual.getInt("loc_y"),
                            actual.getInt("loc_z"),
                            actual.getInt("heading")))
                    .containsExactly(100.0, 50.0, 1, 2, 3, 4);
        }
    }

    private static GrandBoss liveBoss() {
        final GrandBoss boss = mock(GrandBoss.class);
        when(boss.getId()).thenReturn(LISTED_BOSS_ID);
        when(boss.getCurrentHp()).thenReturn(100.0);
        when(boss.getCurrentMp()).thenReturn(50.0);
        when(boss.getX()).thenReturn(1);
        when(boss.getY()).thenReturn(2);
        when(boss.getZ()).thenReturn(3);
        when(boss.getHeading()).thenReturn(4);
        return boss;
    }

    private static BossZone zone(int id) {
        final BossZone zone = mock(BossZone.class);
        when(zone.getId()).thenReturn(id);
        return zone;
    }
}
