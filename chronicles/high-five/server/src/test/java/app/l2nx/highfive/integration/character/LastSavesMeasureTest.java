/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.model.CharacterVariable;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.pet.PetRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/** Throwaway: how long the last saves of a stop take in the database. */
@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class LastSavesMeasureTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final int ITEMS = 164;

    private final ItemRepository itemRows =
            new ItemRepository(JDBC, registry, DATA.template(), new PetRepository(JDBC, registry));

    record Saved(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "character";
        }
    }

    @ParameterizedTest
    @CsvSource({"1000, 5, 3", "10000, 5, 3", "10000, 30, 20"})
    void lastSaves(int characters, int changedItems, int changedVariables, Loop loop) throws Exception {
        final List<UUID> ids = new ArrayList<>();
        final List<Object[]> characterArgs = new ArrayList<>();
        for (int i = 0; i < characters; i++) {
            final UUID id = EntityIds.next();
            ids.add(id);
            characterArgs.add(new Object[] {
                id, EntityIds.next(), "m" + id.toString().replace("-", "").substring(14)
            });
        }
        JDBC_TEMPLATE.batchUpdate("""
            INSERT INTO characters (id, account_id, name, race, sex, face, hair_style, hair_color, class_id, base_class_id,
                character_level, max_hp, current_hp, max_cp, current_cp, max_mp, current_mp, x, y, z, created_at, last_access_at)
            VALUES (?, ?, ?, 'HUMAN', 'MALE', 0, 0, 0, 0, 0, 1, 100, 100, 50, 50, 30, 30, 0, 0, 0, now(), now())
            """, characterArgs);
        JDBC_TEMPLATE.update("""
            INSERT INTO items (id, owner_id, item_template_id, count, enchant_level, location, location_slot, custom_type1, custom_type2)
            SELECT gen_random_uuid(), c.id, 1000 + n, 5, 0, 'INVENTORY', n, 0, 0 FROM characters c, generate_series(1, ?) n
            WHERE NOT EXISTS (SELECT 1 FROM items i WHERE i.owner_id = c.id)
            """, ITEMS);
        JDBC_TEMPLATE.update("""
            INSERT INTO character_variables (character_id, name, content)
            SELECT c.id, 'v' || n, '1' FROM characters c, generate_series(1, 20) n ON CONFLICT DO NOTHING
            """);
        final Map<UUID, List<ItemEntity>> changedOf = new HashMap<>();
        final List<Aggregate> aggregates = new ArrayList<>();
        final Map<UUID, List<UUID>> itemIds = new HashMap<>();
        JDBC_TEMPLATE.query(
                "SELECT id, owner_id, item_template_id, location_slot FROM items WHERE location_slot <= ? ORDER BY owner_id",
                rs -> {
                    final UUID owner = rs.getObject("owner_id", UUID.class);
                    changedOf
                            .computeIfAbsent(owner, _ -> new ArrayList<>())
                            .add(ItemEntity.builder()
                                    .id(rs.getObject("id", UUID.class))
                                    .ownerId(owner)
                                    .itemTemplateId(rs.getInt("item_template_id"))
                                    .count(5)
                                    .location(app.l2nx.highfive.entity.item.enums.ItemLocation.INVENTORY)
                                    .locationSlot(rs.getInt("location_slot"))
                                    .version(1)
                                    .build());
                },
                changedItems);
        for (UUID id : ids) {
            final Map<UUID, ItemEntity> saved =
                    changedOf.get(id).stream().collect(Collectors.toMap(ItemEntity::id, Function.identity()));
            final List<ItemEntity> now = changedOf.get(id).stream()
                    .map(item -> item.toBuilder().count(6).build())
                    .toList();
            final List<CharacterVariable> before = new ArrayList<>();
            final List<CharacterVariable> after = new ArrayList<>();
            for (int n = 1; n <= changedVariables; n++) {
                final CharacterVariable row = CharacterVariable.builder()
                        .id(new CharacterVariable.Key(id, "v" + n))
                        .content("1")
                        .build();
                before.add(row);
                after.add(row.toBuilder().content("2").build());
            }
            aggregates.add(new Saved(
                    id,
                    List.of(
                            AggregatePart.keyed(
                                    "character_variables",
                                    before,
                                    () -> after,
                                    CharacterVariable::id,
                                    new TemplatePartWriter<>(DATA.template()),
                                    () -> before),
                            AggregatePart.keyed(
                                    "items", saved.values(), () -> now, ItemEntity::id, itemRows, () -> now))));
        }
        final ExecutorService executor = Executors.newFixedThreadPool(10);
        final WriteBehind writeBehind = new WriteBehind(
                new AggregateWriter(
                        JDBC_TEMPLATE,
                        new DataSourceTransactionManager(DATA_SOURCE),
                        executor,
                        new SimpleMeterRegistry()),
                new InFlightAggregates(),
                loop,
                WorldLoopExtension.NO_WINDOW,
                new SimpleMeterRegistry());
        WorldLoopExtension.runInPass(() -> aggregates.forEach(writeBehind::register));
        final AtomicBoolean done = new AtomicBoolean();
        final long start = System.nanoTime();
        WorldLoopExtension.runInPass(() -> writeBehind.saveAll(() -> done.set(true)));
        final long begun = System.nanoTime();
        while (!done.get()) {
            Thread.sleep(2);
            WorldLoopExtension.passAfter(Duration.ZERO);
        }
        final long end = System.nanoTime();
        executor.shutdown();
        System.out.printf(
                "LASTSAVES characters=%d items=%d variables=%d begin=%d ms all=%d ms fsync=%s sync=%s pool=%d%n",
                characters,
                changedItems,
                changedVariables,
                (begun - start) / 1_000_000,
                (end - start) / 1_000_000,
                JDBC_TEMPLATE.queryForObject("SHOW fsync", String.class),
                JDBC_TEMPLATE.queryForObject("SHOW synchronous_commit", String.class),
                ((com.zaxxer.hikari.HikariDataSource) DATA_SOURCE).getMaximumPoolSize());
        assertThat(JDBC_TEMPLATE.queryForObject(
                        "SELECT count(*) FROM character_variables WHERE content = '2'", Long.class))
                .isGreaterThanOrEqualTo((long) characters * changedVariables);
    }
}
