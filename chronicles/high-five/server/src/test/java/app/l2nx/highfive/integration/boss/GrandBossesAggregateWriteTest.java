/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.boss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.raidboss.GrandBossData;
import app.l2nx.highfive.raidboss.GrandBossManager;
import app.l2nx.highfive.raidboss.GrandBossSpawn;
import app.l2nx.highfive.raidboss.GrandBossesAggregate;
import app.l2nx.highfive.raidboss.repository.GrandBossStateRepository;
import app.l2nx.highfive.raidboss.repository.GrandBossZoneCharacterRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/** Every table of the grand bosses: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class GrandBossesAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID GRAND_BOSSES_ID = AggregateIds.named(GrandBossesAggregate.TYPE);
    private static final int STORED_BOSS_ID = 29_001;
    private static final int NEW_BOSS_ID = 29_006;
    private static final int ZONE_ID = 12_007;

    private final GrandBossStateRepository stateRows = DATA.repository(GrandBossStateRepository.class);
    private final GrandBossZoneCharacterRepository zoneCharacterRows =
            DATA.repository(GrandBossZoneCharacterRepository.class);
    private final GrandBossManager manager = new GrandBossManager(stateRows, zoneCharacterRows, DATA.template());
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private BossZone zone;
    private int entrant;

    @BeforeEach
    void storeBosses() {
        new IdManager(registry);
        final GrandBossData bosses = mock(GrandBossData.class);
        when(bosses.getBosses())
                .thenReturn(List.of(
                        GrandBossSpawn.builder().npcId(STORED_BOSS_ID).build(),
                        GrandBossSpawn.builder().npcId(NEW_BOSS_ID).build()));
        bind(GrandBossData.class, GrandBossData::getInstance, bosses);
        final NpcData npcs = mock(NpcData.class);
        when(npcs.getTemplate(anyInt())).thenReturn(mock(NpcTemplate.class));
        bind(NpcData.class, NpcData::getInstance, npcs);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM grand_boss_zone_characters").update();
        JDBC.sql("DELETE FROM grand_boss_states").update();
        final UUID entrantId = insertCharacter();
        entrant = registry.handleOf(entrantId);
        JDBC.sql("""
            INSERT INTO grand_boss_states (npc_id, status, current_hp, current_mp, x, y, z, heading)
            VALUES (?, 1, 900.5, 300.25, 10, 20, -30, 400)\
            """).param(STORED_BOSS_ID).update();
        JDBC.sql("INSERT INTO grand_boss_zone_characters (character_id, zone_id) VALUES (?, ?)")
                .params(entrantId, ZONE_ID)
                .update();
        zone = WorldLoopExtension.callInPass(() -> new BossZone(ZONE_ID));
        WorldLoopExtension.runInPass(manager::load);
    }

    @AfterEach
    void releaseBridges() {
        bridges.forEach(MockedStatic::close);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private Player player(int objectId) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.getCharacterId()).thenReturn(registry.assignId(objectId));
        return player;
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(GRAND_BOSSES_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteEveryTableAsMemoryHoldsIt(Consumer<GrandBossesAggregateWriteTest> change) {
            WorldLoopExtension.runInPass(() -> change.accept(GrandBossesAggregateWriteTest.this));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            WorldLoopExtension.runInPass(() -> {
                assertThat(stateRows.findAll()).containsExactlyInAnyOrderElementsOf(manager.stateRows());
                assertThat(zoneCharacterRows.findAll())
                        .containsExactlyInAnyOrderElementsOf(manager.zoneCharacterRows());
            });
        }

        static Stream<Named<Consumer<GrandBossesAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of("grand_boss_states: insert", t -> t.manager.setStatus(NEW_BOSS_ID, 1)),
                    Named.of("grand_boss_states: update", t -> t.manager.setStatus(STORED_BOSS_ID, 3)),
                    Named.of(
                            "grand_boss_zone_characters: insert",
                            t -> t.zone.allowPlayerEntry(t.player(t.registry.handleOf(insertCharacter())), 60)),
                    Named.of("grand_boss_zone_characters: delete", t -> t.zone.removePlayer(t.player(t.entrant))),
                    Named.of(
                            "grand_boss_zone_characters: delete of a deleted character",
                            t -> t.manager.forgetCharacter(t.entrant, t.registry.assignId(t.entrant))));
        }

        @Test
        void recordDeath_shouldBeStoredWithoutWaitingForTheWindow() {
            final Instant comesBack = Instant.parse("2026-12-28T13:02:12.070Z");

            WorldLoopExtension.runInPass(() -> manager.recordDeath(STORED_BOSS_ID, 3, comesBack));

            assertThat(stateRows.findById(STORED_BOSS_ID)).hasValueSatisfying(row -> {
                assertThat(row.status()).isEqualTo(3);
                assertThat(row.respawnAt()).isEqualTo(comesBack);
            });
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(GRAND_BOSSES_ID));

            assertThat(actual).isFalse();
        }
    }
}
