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

/** Throwaway: 200 tickets of 20 players, all of whom share the hired of one castle. */
@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class TicketsMeasureTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final int ITEMS = 164;

    private final ItemRepository itemRows =
            new ItemRepository(JDBC, new org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate(JDBC_TEMPLATE), registry, DATA.template(), new PetRepository(JDBC, registry));

    record Saved(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "character";
        }
    }

    @ParameterizedTest
    @CsvSource({
        "20, 200, 1000, true", "20, 200, 1000, true", "20, 200, 1000, true",
        "20, 200, 5000, true", "20, 200, 5000, true", "20, 200, 5000, true",
        "20, 200, 5000, false", "20, 200, 5000, false", "20, 200, 5000, false",
        "1, 200, 1000, true", "1, 200, 1000, true", "1, 200, 1000, true",
        "1, 200, 5000, true", "1, 200, 5000, true", "1, 200, 5000, true",
        "1, 200, 200, true", "1, 200, 200, true", "1, 200, 200, true"
    })
    void tickets(int players, int tickets, int overMillis, boolean together, Loop loop) throws Exception {
        JDBC_TEMPLATE.update("DELETE FROM castle_mercenaries");
        final List<UUID> ids = new ArrayList<>();
        final Map<UUID, List<ItemEntity>> bags = new HashMap<>();
        for (int i = 0; i < players; i++) {
            final UUID id = insertCharacter();
            ids.add(id);
            final List<ItemEntity> bag = new ArrayList<>();
            for (int n = 0; n < ITEMS; n++) {
                bag.add(ItemEntity.builder()
                        .id(insertItem(id, 1_000 + n, 1_000))
                        .ownerId(id)
                        .itemTemplateId(1_000 + n)
                        .count(1_000)
                        .location(app.l2nx.highfive.entity.item.enums.ItemLocation.INVENTORY)
                        .locationSlot(0)
                        .version(1)
                        .build());
            }
            bags.put(id, bag);
        }
        final ExecutorService executor = Executors.newFixedThreadPool(10);
        final SimpleMeterRegistry meters = new SimpleMeterRegistry();
        final WriteBehind writeBehind = new WriteBehind(
                new AggregateWriter(JDBC_TEMPLATE, new DataSourceTransactionManager(DATA_SOURCE), executor, meters),
                new InFlightAggregates(),
                loop,
                WorldLoopExtension.NO_WINDOW,
                meters);
        final UUID castle = EntityIds.next();
        final List<app.l2nx.highfive.repository.residence.model.CastleMercenary> hired = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> {
            for (UUID id : ids) {
                final List<ItemEntity> bag = bags.get(id);
                writeBehind.register(new Saved(
                        id,
                        List.of(new AggregatePart<>(
                                "items",
                                bag.stream().collect(Collectors.toMap(ItemEntity::id, Function.identity())),
                                () -> bag.stream().collect(Collectors.toMap(ItemEntity::id, Function.identity())),
                                new app.l2nx.engine.core.persistence.aggregate.PartWriter<ItemEntity>() {
                                    @Override
                                    public List<ItemEntity> insert(List<ItemEntity> rows) {
                                        return itemRows.insert(rows);
                                    }

                                    @Override
                                    public List<ItemEntity> update(List<ItemEntity> rows) {
                                        // The version of memory does not follow here: written as it stands in the database.
                                        rows.forEach(row -> JDBC_TEMPLATE.update(
                                                "UPDATE items SET count = ?, version = version + 1 WHERE id = ?", row.count(), row.id()));
                                        return rows;
                                    }

                                    @Override
                                    public void delete(java.util.Collection<ItemEntity> rows) {}
                                },
                                held -> bag.stream().collect(Collectors.toMap(ItemEntity::id, Function.identity()))))));
            }
            writeBehind.register(new Saved(
                    castle,
                    List.of(AggregatePart.keyed(
                            "castle_mercenaries",
                            List.of(),
                            () -> List.copyOf(hired),
                            app.l2nx.highfive.repository.residence.model.CastleMercenary::id,
                            new TemplatePartWriter<>(DATA.template()),
                            List::of))));
        });
        final List<Double> waits = new ArrayList<>();
        final java.util.concurrent.atomic.AtomicInteger open = new java.util.concurrent.atomic.AtomicInteger();
        long begin = System.nanoTime();
        final int warmUp = 100;
        for (int round = -warmUp; round < tickets; round++) {
            if (round == 0) {
                while (open.get() > 0) {
                    Thread.sleep(1);
                    WorldLoopExtension.passAfter(Duration.ofMillis(1));
                }
                waits.clear();
                begin = System.nanoTime();
            }
            final int t = Math.max(round, 0);
            final int number = round + warmUp;
            final UUID player = ids.get((round + warmUp) % players);
            WorldLoopExtension.passAfter(Duration.ofMillis(1));
            WorldLoopExtension.runInPass(() -> {
                final List<ItemEntity> bag = bags.get(player);
                bag.set(0, bag.getFirst().toBuilder().count(bag.getFirst().count() - 1).build());
                hired.add(app.l2nx.highfive.repository.residence.model.CastleMercenary.builder()
                        .id(EntityIds.next())
                        .castleId(1)
                        .npcId(35_010)
                        .x(number)
                        .y(0)
                        .z(0)
                        .build());
                writeBehind.move(() -> {
                    writeBehind.join(player);
                    if (together) {
                        writeBehind.join(castle);
                    }
                });
            });
            final long asked = System.nanoTime();
            open.incrementAndGet();
            WorldLoopExtension.runInPass(() -> writeBehind.save(
                    player, app.l2nx.engine.core.persistence.aggregate.CommitMode.SYNCHRONOUS, outcome -> {
                        assertThat(outcome.getClass().getSimpleName()).isEqualTo("Committed");
                        waits.add((System.nanoTime() - asked) / 1e6);
                        open.decrementAndGet();
                    }));
            while (System.nanoTime() - begin < (long) (t + 1) * overMillis * 1_000_000L / tickets) {
                Thread.sleep(1);
                WorldLoopExtension.passAfter(Duration.ofMillis(1));
            }
        }
        while (open.get() > 0) {
            Thread.sleep(1);
            WorldLoopExtension.passAfter(Duration.ofMillis(1));
        }
        executor.shutdown();
        final List<Double> firstHalf = new ArrayList<>(waits.subList(0, waits.size() / 2));
        final List<Double> lastHalf = new ArrayList<>(waits.subList(waits.size() / 2, waits.size()));
        firstHalf.sort(null);
        lastHalf.sort(null);
        waits.sort(null);
        final var members = meters.find(WriteBehind.LINKED_MEMBERS).summaries();
        System.out.printf(
                "TICKETS players=%d tickets=%d over=%d ms together=%s waits ms: median=%.1f p99=%.1f max=%.1f medians of the halves=%.1f %.1f max of the halves=%.1f %.1f groups=%d largest=%.0f stored=%d%n",
                players,
                tickets,
                overMillis,
                together,
                waits.get(waits.size() / 2),
                waits.get(waits.size() * 99 / 100),
                waits.getLast(),
                firstHalf.get(firstHalf.size() / 2),
                lastHalf.get(lastHalf.size() / 2),
                firstHalf.getLast(),
                lastHalf.getLast(),
                members.stream().mapToLong(m -> m.count()).sum(),
                members.stream().mapToDouble(m -> m.max()).max().orElse(0),
                JDBC_TEMPLATE.queryForObject("SELECT count(*) FROM castle_mercenaries", Long.class));
    }
}
