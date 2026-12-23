/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.residence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.data.holders.FortTemplate;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.FortData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.data.xml.StaticObjectData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.actor.instance.StaticObject;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.FortDoorUpgradeRepository;
import app.l2nx.highfive.repository.residence.FortFunctionRepository;
import app.l2nx.highfive.repository.residence.FortStateRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/** Every table of a fort's aggregate: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("FeatureConfig")
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class FortAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final AtomicInteger FORT_IDS = new AtomicInteger(3000);
    private static final String FORT_NAME = "Testfort";
    private static final long RATE = 86_400_000L;

    private final FortStateRepository stateRows = DATA.repository(FortStateRepository.class);
    private final FortFunctionRepository functionRows = DATA.repository(FortFunctionRepository.class);
    private final FortDoorUpgradeRepository doorUpgradeRows = DATA.repository(FortDoorUpgradeRepository.class);
    private final FortManager manager = new FortManager(stateRows, functionRows, doorUpgradeRows, DATA.template());
    private final ClanTable clans = mock(ClanTable.class);
    private final FortData forts = mock(FortData.class);
    private final Clan owner = mock(Clan.class);
    private final List<Door> doors = new ArrayList<>();
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private final int[] fortConfig = new int[3];
    private int fortId;
    private int firstDoor;
    private int secondDoor;
    private Fort fort;

    @BeforeEach
    void storeFort() {
        fortConfig[0] = FeatureConfig.FS_UPDATE_FRQ;
        fortConfig[1] = FeatureConfig.FS_MAX_SUPPLY_LEVEL;
        fortConfig[2] = FeatureConfig.FS_MAX_OWN_TIME;
        // An owned fort schedules its periodic update from these.
        FeatureConfig.FS_UPDATE_FRQ = 360;
        FeatureConfig.FS_MAX_SUPPLY_LEVEL = 6;
        FeatureConfig.FS_MAX_OWN_TIME = 168;
        new IdManager(registry);
        fortId = FORT_IDS.incrementAndGet();
        firstDoor = fortId * 10;
        secondDoor = firstDoor + 1;
        final UUID ownerId = insertClan();
        when(owner.getId()).thenReturn(registry.handleOf(ownerId));
        when(owner.getPersistentId()).thenReturn(ownerId);
        doCallRealMethod().when(owner).saveWithResidence(any());
        when(clans.getClan(registry.handleOf(ownerId))).thenReturn(owner);
        bind(ClanTable.class, ClanTable::getInstance, clans);
        final FortTemplate template = new FortTemplate(fortId, FORT_NAME, 0, List.of(), List.of());
        when(forts.getForts()).thenReturn(List.of(template));
        when(forts.getFort(fortId)).thenReturn(template);
        bind(FortData.class, FortData::getInstance, forts);
        final StaticObject flagPole = mock(StaticObject.class);
        when(flagPole.getType()).thenReturn(3);
        when(flagPole.getName()).thenReturn(FORT_NAME + " Flagpole");
        final StaticObjectData staticObjects = mock(StaticObjectData.class);
        when(staticObjects.getStaticObjects()).thenReturn(List.of(flagPole));
        bind(StaticObjectData.class, StaticObjectData::getInstance, staticObjects);
        final SkillTreeData skillTree = mock(SkillTreeData.class);
        when(skillTree.getAvailableResidentialSkills(anyInt())).thenReturn(List.of());
        bind(SkillTreeData.class, SkillTreeData::getInstance, skillTree);
        bind(ZoneManager.class, ZoneManager::getInstance, mock(ZoneManager.class));
        final DoorData doorData = mock(DoorData.class);
        when(doorData.getDoors()).thenReturn(doors);
        bind(DoorData.class, DoorData::getInstance, doorData);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("""
            INSERT INTO fort_states (
                fort_id, owner_clan_id, owned_since, siege_at, contract_state, contracted_castle_id, supply_level)
            VALUES (?, ?, ?, ?, 2, 1, 3)\
            """)
                .params(fortId, ownerId, JdbcTimes.utc(NOW), JdbcTimes.utc(NOW.plus(Duration.ofDays(1))))
                .update();
        // The paid periods end after the test clock: no fee falls due while the test runs.
        JDBC.sql("""
            INSERT INTO fort_functions (fort_id, function_type, function_level, lease, rate_ms, ends_at)
            VALUES (?, 1, 1, 100, ?, ?), (?, 2, 1, 100, ?, ?)\
            """)
                .params(fortId, RATE, JdbcTimes.utc(NOW), fortId, RATE, JdbcTimes.utc(NOW))
                .update();
        JDBC.sql("INSERT INTO fort_door_upgrades (door_id, fort_id, hp, p_def, m_def) VALUES (?, ?, 100, 10, 10)")
                .params(firstDoor, fortId)
                .update();
        WorldLoopExtension.runInPass(manager::loadInstances);
        fort = WorldLoopExtension.callInPass(() -> manager.getFortById(fortId));
        doors.add(door(firstDoor));
        doors.add(door(secondDoor));
        WorldLoopExtension.runInPass(fort::activateInstance);
    }

    @AfterEach
    void releaseBridges() {
        bridges.forEach(MockedStatic::close);
        FeatureConfig.FS_UPDATE_FRQ = fortConfig[0];
        FeatureConfig.FS_MAX_SUPPLY_LEVEL = fortConfig[1];
        FeatureConfig.FS_MAX_OWN_TIME = fortConfig[2];
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private Door door(int doorId) {
        final Door door = StandIns.withVitals(mock(Door.class));
        when(door.getId()).thenReturn(doorId);
        when(door.getFort()).thenAnswer(call -> fort);
        return door;
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(fort.getPersistentId(), CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void assertStoredAsMemoryHolds() {
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        WorldLoopExtension.runInPass(() -> {
            assertThat(stateRows.findById(fortId).stream().toList()).isEqualTo(fort.stateRows());
            assertThat(functionRows.findAllByFortId(fortId)).containsExactlyInAnyOrderElementsOf(fort.functionRows());
            assertThat(doorUpgradeRows.findAllByFortId(fortId))
                    .containsExactlyInAnyOrderElementsOf(fort.doorUpgradeRows());
        });
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteEveryTableAsMemoryHoldsIt() {
            WorldLoopExtension.runInPass(() -> {
                fort.setFortState(1, 0);
                fort.raiseSupplyLeveL();
                fort.getFunction(Fort.FUNC_TELEPORT).change(2, 200);
                fort.removeFunction(Fort.FUNC_RESTORE_HP);
                fort.updateFunctions(mock(Player.class), Fort.FUNC_RESTORE_MP, 1, 0, RATE, true);
                fort.upgradeDoor(firstDoor, 200, 20, 20);
                fort.upgradeDoor(secondDoor, 50, 5, 5);
            });
            // The new function takes its first renewal before the save, so the save sees its end time.
            WorldLoopExtension.passAfter(Duration.ZERO);

            save();

            assertStoredAsMemoryHolds();
        }

        @Test
        void save_shouldDeleteTheRowsMemoryDropped() {
            WorldLoopExtension.runInPass(() -> {
                fort.removeUpgrade();
                fort.removeOwner();
            });

            save();

            assertStoredAsMemoryHolds();
            assertThat(functionRows.findAllByFortId(fortId)).isEmpty();
            assertThat(doorUpgradeRows.findAllByFortId(fortId)).isEmpty();
        }

        @Test
        void save_shouldInsertTheState_whenTheDatabaseHasNone() {
            JDBC.sql("DELETE FROM fort_states WHERE fort_id = ?").param(fortId).update();
            final FortManager firstStart = new FortManager(stateRows, functionRows, doorUpgradeRows, DATA.template());
            WorldLoopExtension.runInPass(firstStart::loadInstances);
            fort = WorldLoopExtension.callInPass(() -> firstStart.getFortById(fortId));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(stateRows.findById(fortId).stream().toList())
                    .isEqualTo(WorldLoopExtension.callInPass(fort::stateRows));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(fort.getPersistentId()));

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class SetOwner {
        /** The owner column is unique, and nobody saves the fort that was lost before the one that is taken. */
        @Test
        void setOwner_shouldSaveTheFortTheClanLostBeforeWithTheOneItTakes() {
            bind(FortSiegeManager.class, FortSiegeManager::getInstance, mock(FortSiegeManager.class));
            final int otherId = FORT_IDS.incrementAndGet();
            final FortTemplate template = new FortTemplate(otherId, FORT_NAME, 0, List.of(), List.of());
            when(forts.getForts()).thenReturn(List.of(template));
            when(forts.getFort(otherId)).thenReturn(template);
            WorldLoopExtension.runInPass(manager::loadInstances);
            final Fort other = WorldLoopExtension.callInPass(() -> manager.getFortById(otherId));
            WorldLoopExtension.runInPass(other::activateInstance);

            WorldLoopExtension.runInPass(fort::removeOwner);
            WorldLoopExtension.runInPass(() -> other.setOwner(owner, false));
            WorldLoopExtension.runInPass(() ->
                    WorldPartition.writeBehind().save(other.getPersistentId(), CommitMode.SYNCHRONOUS, outcomes::add));
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertStoredAsMemoryHolds();
            assertThat(stateRows.findById(otherId).orElseThrow().ownerClanId()).isEqualTo(owner.getPersistentId());
        }
    }
}
