/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.holders.player.CursedWeapon;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.item.CursedWeaponRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import java.time.Duration;
import java.time.ZoneOffset;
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
import org.springframework.scheduling.TaskScheduler;

/**
 * The cursed weapons in play: what memory holds after a change is what the database holds after a save. It sits in
 * the manager's package, since the datapack parse is not part of what it pins.
 */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CursedWeaponsAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID CURSED_WEAPONS_ID = AggregateIds.named(CursedWeaponsAggregate.TYPE);
    private static final int ZARICHE = 8190;
    private static final int AKAMANAH = 8689;

    private final CursedWeaponRepository weaponRows = DATA.repository(CursedWeaponRepository.class);
    private final CursedWeaponsManager manager = new CursedWeaponsManager(
            weaponRows,
            mock(CharacterRepository.class),
            mock(ItemRepository.class),
            mock(ItemManager.class),
            TRANSACTIONS,
            DATA.template(),
            new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)));
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    private MockedStatic<PlayerPersistenceManager> persistence;
    private MockedStatic<SkillData> skills;
    private MockedStatic<ItemData> items;
    private CursedWeapon zariche;
    private CursedWeapon akamanah;
    private int holder;

    @BeforeEach
    void storeWeapons() {
        new IdManager(registry);
        skills = mockStatic(SkillData.class);
        skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
        items = mockStatic(ItemData.class);
        items.when(ItemData::getInstance).thenReturn(mock(ItemData.class));
        persistence = mockStatic(PlayerPersistenceManager.class);
        persistence.when(PlayerPersistenceManager::getInstance).thenReturn(mock(PlayerPersistenceManager.class));
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM cursed_weapons").update();
        final UUID holderId = insertCharacter();
        holder = registry.handleOf(holderId);
        JDBC.sql("""
            INSERT INTO cursed_weapons (
                item_template_id, character_id, holder_karma, holder_pk_kills, kill_count, ends_at)
            VALUES (?, ?, 10, 2, 4, ?)\
            """)
                .params(
                        ZARICHE,
                        holderId,
                        WorldLoopExtension.WALL_START.plus(Duration.ofDays(1)).atOffset(ZoneOffset.UTC))
                .update();
        zariche = weapon(ZARICHE);
        akamanah = weapon(AKAMANAH);
        final Int2ObjectLinkedOpenHashMap<CursedWeapon> definitions = new Int2ObjectLinkedOpenHashMap<>();
        definitions.put(ZARICHE, zariche);
        definitions.put(AKAMANAH, akamanah);
        WorldLoopExtension.runInPass(() -> manager.restore(definitions));
    }

    @AfterEach
    void releasePersistence() {
        persistence.close();
        skills.close();
        items.close();
    }

    private static CursedWeapon weapon(int itemId) {
        return WorldLoopExtension.callInPass(() -> {
            final CursedWeapon weapon = new CursedWeapon(itemId, 3603, "Cursed");
            weapon.setDuration(300);
            weapon.setDurationLost(3);
            weapon.setStageKills(10);
            return weapon;
        });
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(CURSED_WEAPONS_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheWeaponsAsMemoryHoldsThem(Consumer<CursedWeaponsAggregateWriteTest> change) {
            WorldLoopExtension.runInPass(() -> change.accept(CursedWeaponsAggregateWriteTest.this));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(weaponRows.findAll())
                    .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(manager::weaponRows));
        }

        static Stream<Named<Consumer<CursedWeaponsAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of("insert: a weapon taken up", t -> {
                        t.akamanah.setPlayerId(t.holder);
                        t.akamanah.setEndTime(WorldLoopExtension.WALL_START
                                .plus(Duration.ofDays(2))
                                .toEpochMilli());
                        t.akamanah.reActivate();
                    }),
                    Named.of("update: a kill", t -> t.zariche.increaseKills()),
                    Named.of("delete: the weapon's end", t -> t.zariche.endOfLife()),
                    Named.of(
                            "delete: its holder deleted",
                            t -> t.manager.forgetCharacter(t.holder, t.registry.assignId(t.holder))));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(CURSED_WEAPONS_ID));

            assertThat(actual).isFalse();
        }
    }
}
