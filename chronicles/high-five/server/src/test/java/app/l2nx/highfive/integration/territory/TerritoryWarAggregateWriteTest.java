/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.territory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.Setting;
import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.SpawnPoint;
import app.l2nx.highfive.data.holders.TerritorySpawn;
import app.l2nx.highfive.data.holders.TerritoryTemplate;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.TerritoryData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.TerritoryWarAggregate;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.territory.TerritoryRegistrationRepository;
import app.l2nx.highfive.repository.territory.TerritoryStateRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarHeadquartersRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarRepository;
import app.l2nx.highfive.repository.territory.TerritoryWarRuinRepository;
import app.l2nx.highfive.repository.territory.model.TerritoryWar;
import app.l2nx.highfive.repository.territory.model.TerritoryWar.Course;
import app.l2nx.highfive.territory.TerritoryWarSettings;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.test.util.ReflectionTestUtils;

/** Every table of the territory war's aggregate: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class TerritoryWarAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID TERRITORY_WAR_ID = AggregateIds.named(TerritoryWarAggregate.TYPE);
    private static final Instant BEGAN = Instant.parse("2026-01-05T10:00:00Z");
    private static final int GLUDIO = 1;
    private static final int DION = 2;

    private final TerritoryStateRepository stateRows = DATA.repository(TerritoryStateRepository.class);
    private final TerritoryRegistrationRepository registrationRows =
            DATA.repository(TerritoryRegistrationRepository.class);
    private final TerritoryWarRepository warRows = DATA.repository(TerritoryWarRepository.class);
    private final TerritoryWarRuinRepository ruinRows = DATA.repository(TerritoryWarRuinRepository.class);
    private final TerritoryWarHeadquartersRepository headquartersRows =
            DATA.repository(TerritoryWarHeadquartersRepository.class);
    private final TerritoryWarManager manager = new TerritoryWarManager(
            registrationRows,
            stateRows,
            warRows,
            ruinRows,
            headquartersRows,
            DATA.template(),
            Setting.of(TerritoryWarSettings.class).get());
    private final ClanTable clans = mock(ClanTable.class);
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private MockedConstruction<Spawn> wards;
    private Clan registered;
    private int mercenaryId;

    @BeforeEach
    void storeTerritories() {
        new IdManager(registry);
        bind(ClanTable.class, ClanTable::getInstance, clans);
        final TerritoryData territories = mock(TerritoryData.class);
        when(territories.getTerritories()).thenReturn(List.of(territory(GLUDIO), territory(DION)));
        bind(TerritoryData.class, TerritoryData::getInstance, territories);
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastleById(anyInt())).thenReturn(mock(Castle.class));
        bind(CastleManager.class, CastleManager::getInstance, castles);
        wards = mockConstruction(
                Spawn.class,
                (spawn, context) -> when(spawn.doSpawn(anyBoolean())).thenReturn(mock(Npc.class)));
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        registered = clan(insertClan());
        mercenaryId = registry.handleOf(insertCharacter());
        JDBC.sql("DELETE FROM territory_registrations").update();
        JDBC.sql("DELETE FROM territory_states").update();
        JDBC.sql("""
            INSERT INTO territory_states (territory_id, owned_ward_territory_ids, npc_kill_count, captured_ward_count)
            VALUES (81, '{81}', 4, 2), (82, '{82}', 0, 0)\
            """).update();
        JDBC.sql("""
            INSERT INTO territory_registrations (castle_id, registrant_id, registrant_type)
            VALUES (?, ?, 'CLAN'), (?, ?, 'MERCENARY')\
            """)
                .params(GLUDIO, registered.getPersistentId(), DION, registry.assignId(mercenaryId))
                .update();
        WorldLoopExtension.runInPass(manager::load);
    }

    @AfterEach
    void releaseBridges() {
        wards.close();
        bridges.forEach(MockedStatic::close);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    // Nine ward places, as every territory of the datapack has.
    private static TerritoryTemplate territory(int castleId) {
        return TerritoryTemplate.builder()
                .id(castleId + 80)
                .castleId(castleId)
                .fortId(100 + castleId)
                .spawns(IntStream.range(0, 9)
                        .mapToObj(i -> new TerritorySpawn(3, 0, new SpawnPoint(i, castleId, 0, 0)))
                        .toList())
                .build();
    }

    private Clan clan(UUID id) {
        final Clan clan = mock(Clan.class);
        when(clan.getId()).thenReturn(registry.handleOf(id));
        when(clan.getPersistentId()).thenReturn(id);
        when(clans.getClan(registry.handleOf(id))).thenReturn(clan);
        return clan;
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(TERRITORY_WAR_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void assertStoredAsMemoryHolds() {
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        WorldLoopExtension.runInPass(() -> {
            assertThat(stateRows.findAll()).containsExactlyInAnyOrderElementsOf(manager.stateRows());
            assertThat(registrationRows.findAll()).containsExactlyInAnyOrderElementsOf(manager.registrationRows());
        });
    }

    private static TerritoryWar war(Course course) {
        return TerritoryWar.builder().beginsAt(BEGAN).course(course).build();
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteEveryTableAsMemoryHoldsIt() {
            final Clan newcomer = clan(insertClan());
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(registry.handleOf(insertCharacter()));
            when(player.getLevel()).thenReturn(85);
            when(player.getPlayerClass()).thenReturn(PlayerClass.GLADIATOR);
            WorldLoopExtension.runInPass(() -> {
                manager.addTerritoryWard(DION + 80, GLUDIO, DION, false);
                manager.removeClan(GLUDIO, registered);
                manager.registerClan(GLUDIO, newcomer);
                manager.registerMerc(DION, player);
            });

            save();

            assertStoredAsMemoryHolds();
        }

        @Test
        void save_shouldDeleteTheRegistrationsMemoryDropped() {
            final Player mercenary = mock(Player.class);
            when(mercenary.getObjectId()).thenReturn(mercenaryId);
            WorldLoopExtension.runInPass(() -> {
                manager.removeClan(GLUDIO, registered);
                manager.removeMerc(DION, mercenary);
            });

            save();

            assertStoredAsMemoryHolds();
            assertThat(registrationRows.findAll()).isEmpty();
        }

        @Test
        void save_shouldInsertTheStates_whenTheDatabaseHasNone() {
            JDBC.sql("DELETE FROM territory_states").update();
            final TerritoryWarManager firstStart = new TerritoryWarManager(
                    registrationRows,
                    stateRows,
                    warRows,
                    ruinRows,
                    headquartersRows,
                    DATA.template(),
                    Setting.of(TerritoryWarSettings.class).get());
            WorldLoopExtension.runInPass(firstStart::load);

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(stateRows.findAll())
                    .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(firstStart::stateRows));
        }

        /** Until it stands again nothing shows a war, and that must not take it for ended. */
        @Test
        void save_shouldKeepTheWarTheServerWentDownIn() {
            JDBC.sql("INSERT INTO territory_wars VALUES (?, 'UNDER_WAY')")
                    .param(JdbcTimes.utc(BEGAN))
                    .update();
            JDBC.sql("INSERT INTO territory_war_ruins VALUES (7)").update();
            JDBC.sql("INSERT INTO territory_war_headquarters VALUES (?, true, 1, 2, 3, 4)")
                    .param(insertClan())
                    .update();
            final TerritoryWarManager restarted = new TerritoryWarManager(
                    registrationRows,
                    stateRows,
                    warRows,
                    ruinRows,
                    headquartersRows,
                    DATA.template(),
                    Setting.of(TerritoryWarSettings.class).get());

            WorldLoopExtension.runInPass(restarted::load);

            assertThat(WorldLoopExtension.<Boolean>callInPass(
                            () -> WorldPartition.writeBehind().hasUnsavedChanges(TERRITORY_WAR_ID)))
                    .isFalse();
            WorldLoopExtension.runInPass(() -> {
                assertThat(restarted.warRows()).containsExactly(war(Course.UNDER_WAY));
                assertThat(restarted.ruinRows()).hasSize(1);
                assertThat(restarted.headquartersRows()).hasSize(1);
                ReflectionTestUtils.setField(restarted, "interrupted", null);
            });

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(warRows.findAll()).containsExactly(war(Course.OVER));
            assertThat(ruinRows.findAll()).isEmpty();
            assertThat(headquartersRows.findAll()).isEmpty();
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(TERRITORY_WAR_ID));

            assertThat(actual).isFalse();
        }
    }
}
