/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.HolderReader;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.character.repository.ItemRows;
import app.l2nx.highfive.character.repository.ItemsPart;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterItemReuseRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.CharacterItemReuse;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.DefaultTransactionStatus;

/**
 * Traders whose rows the database refuses now and then: for a value no row may have, or for a foreign key. What it
 * takes stays whole, and it never holds more than memory.
 */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RefusedItemsTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final EtcItem TEMPLATE = new EtcItem(new StatSet(Map.of("item_id", 1060, "name", "Coin")));
    private static final byte NO_ELEMENT = 9;
    private static final int STEPS = 40;

    private final ItemRepository items = new ItemRepository(
            JDBC,
            new NamedParameterJdbcTemplate(JDBC_TEMPLATE),
            registry,
            DATA.template(),
            new PetRepository(JDBC, registry));
    private final CharacterRepository characters = new CharacterRepository(JDBC, registry, DATA.template());
    private final CharacterItemReuseRepository reuses = DATA.repository(CharacterItemReuseRepository.class);
    private final IdManager ids = new IdManager(registry);

    private record Traded(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "character";
        }
    }

    private final class Trader {
        private final UUID id = insertCharacter();
        private final int handle = registry.handleOf(id);
        private final ItemHolding holding = new ItemHolding(() -> id, _ -> {});
        private final List<Item> bag = new ArrayList<>();
        private final List<CharacterItemReuse> reused = new ArrayList<>();
        private CharacterEntity row =
                characters.findById(id).orElseThrow().toBuilder().fame(1_000).build();

        private void register() {
            WorldPartition.writeBehind()
                    .register(new Traded(
                            id,
                            List.of(
                                    AggregatePart.keyed(
                                            "characters",
                                            characters.findById(id).stream().toList(),
                                            () -> List.of(row),
                                            CharacterEntity::id,
                                            new TemplatePartWriter<>(DATA.template()),
                                            () -> characters.findById(id).stream()
                                                    .toList()),
                                    new ItemsPart(id, () -> List.copyOf(bag), holding, registry)
                                            .part(List.of(), items, new HolderReader<>(id, new ItemRows(items))),
                                    AggregatePart.keyed(
                                            "character_item_reuses",
                                            List.of(),
                                            () -> List.copyOf(reused),
                                            CharacterItemReuse::id,
                                            new TemplatePartWriter<>(DATA.template()),
                                            () -> reuses.findAllByCharacterId(id)))));
        }

        private void take(Item item) {
            item.setOwnerId(handle);
            item.setHolder(holding);
            bag.add(item);
        }

        private void create(long count) {
            final Item item = new Item(registry.allocateTransient(), TEMPLATE);
            item.setItemLocation(ItemLocation.INVENTORY);
            item.setCount(count);
            take(item);
        }

        private Map<UUID, ItemEntity> memory() {
            final Map<UUID, ItemEntity> rows = new HashMap<>();
            for (Item item : bag) {
                final UUID itemId = item.getPersistentId();
                rows.put(itemId, item.toEntity(itemId, id));
            }
            return rows;
        }

        private Map<UUID, ItemEntity> database() {
            return items.findHeld(Set.of(id), Set.of()).stream()
                    .collect(Collectors.toMap(ItemEntity::id, item -> item));
        }

        private void heal() {
            reused.clear();
            row = row.toBuilder().title(null).karma(0).build();
            for (Item item : bag) {
                item.clearElementAttr(NO_ELEMENT);
                item.getVariables().remove("");
                item.setItemLocation(ItemLocation.INVENTORY);
                if (item.getCount() == 0) {
                    item.setCount(1);
                }
            }
        }
    }

    private void act(Random random, Trader trader, Trader other) {
        final int action = random.nextInt(15);
        if ((action == 0) || trader.bag.isEmpty()) {
            trader.create(1 + random.nextInt(1_000));
            return;
        }
        final Item item = trader.bag.get(random.nextInt(trader.bag.size()));
        switch (action) {
            case 1 -> item.setElementAttr(NO_ELEMENT, 1);
            case 2 -> item.setItemLocation(ItemLocation.LEASE);
            case 3 -> item.setCount(0);
            case 4 -> trader.reused.add(reuseOfAnItemThatIsNowhere(trader.id));
            case 10 -> trader.row = trader.row.toBuilder().title("").build();
            case 11 -> trader.row = trader.row.toBuilder().karma(-1).build();
            case 12 -> {
                trader.row = trader.row.toBuilder().fame(trader.row.fame() - 10).build();
                trader.create(10);
            }
            case 13 -> item.setItemLocation(ItemLocation.WAREHOUSE);
            case 14 -> item.getVariables().set("", "a name the database refuses");
            case 5, 6 -> {
                trader.bag.remove(item);
                other.take(item);
                ItemHolding.link(trader.holding, other.holding);
            }
            case 7, 8 -> pay(random, item, trader, other);
            default -> item.setEnchantLevel(random.nextInt(20));
        }
    }

    private static void pay(Random random, Item item, Trader trader, Trader other) {
        if ((item.getCount() < 2) || other.bag.isEmpty()) {
            return;
        }
        final long paid = 1 + random.nextInt((int) item.getCount() - 1);
        item.setCount(item.getCount() - paid);
        final Item stack = other.bag.getFirst();
        stack.setCount(stack.getCount() + paid);
        ItemHolding.link(trader.holding, other.holding);
    }

    private static CharacterItemReuse reuseOfAnItemThatIsNowhere(UUID characterId) {
        return CharacterItemReuse.builder()
                .id(CharacterItemReuse.Key.builder()
                        .characterId(characterId)
                        .itemId(EntityIds.next())
                        .build())
                .itemTemplateId(1060)
                .reuseDelayMs(1)
                .reuseEndsAt(NOW)
                .build();
    }

    /** As a logout does: a failed save is tried again. */
    private static void saveUntilCommitted(Trader trader) {
        WorldPartition.writeBehind().save(trader.id, CommitMode.SYNCHRONOUS, outcome -> {
            if (outcome instanceof SaveOutcome.Failed) {
                WorldPartition.loop().schedule(() -> saveUntilCommitted(trader), 1, TimeUnit.SECONDS);
            }
        });
    }

    private static void saveAll(List<Trader> traders) {
        WorldLoopExtension.runInPass(() -> traders.forEach(RefusedItemsTest::saveUntilCommitted));
        for (int second = 0; second < 12; second++) {
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        }
    }

    @RepeatedTest(50)
    void save_shouldKeepEveryCountAndHolder_whateverTheDatabaseRefuses(RepetitionInfo repetition) {
        final Random random = new Random(repetition.getCurrentRepetition());
        final Forgetful transactions = new Forgetful(random);
        WorldLoopExtension.installWriteBehind(
                new AggregateWriter(JDBC_TEMPLATE, transactions, Runnable::run, new SimpleMeterRegistry()));
        final List<Trader> traders =
                WorldLoopExtension.callInPass(() -> List.of(new Trader(), new Trader(), new Trader()));
        WorldLoopExtension.runInPass(() -> traders.forEach(Trader::register));

        for (int step = 0; step < STEPS; step++) {
            final int acting = random.nextInt(traders.size());
            final int other = (acting + 1 + random.nextInt(traders.size() - 1)) % traders.size();
            WorldLoopExtension.runInPass(() -> act(random, traders.get(acting), traders.get(other)));
            WorldLoopExtension.passAfter(Duration.ofMillis(random.nextInt(1_500)));
        }
        transactions.answering = true;
        saveAll(traders);

        WorldLoopExtension.runInPass(() -> traders.forEach(trader -> {
            assertThat(WorldPartition.writeBehind().isLinked(trader.id)).isFalse();
            assertThat(WorldPartition.writeBehind().hasUnsavedChanges(trader.id))
                    .isFalse();
            assertThat(counts(trader.database())).isEqualTo(counts(trader.memory()));
            assertThat(places(trader.database())).containsAllEntriesOf(places(trader.memory()));
            assertThat(characters.findById(trader.id).orElseThrow().fame())
                    .as("what is left of the points the items were paid with")
                    .isEqualTo(trader.row.fame());
        }));

        WorldLoopExtension.runInPass(() -> traders.forEach(Trader::heal));
        saveAll(traders);

        WorldLoopExtension.runInPass(() -> traders.forEach(trader -> {
            assertThat(trader.database()).isEqualTo(trader.memory());
            assertThat(characters.findById(trader.id)).contains(trader.row);
        }));
    }

    /** The place of every item that is somewhere. */
    private static Map<UUID, ItemLocation> places(Map<UUID, ItemEntity> rows) {
        final Map<UUID, ItemLocation> places = new HashMap<>();
        rows.forEach((id, row) -> {
            if ((row.count() > 0) && (row.location() != ItemLocation.LEASE)) {
                places.put(id, row.location());
            }
        });
        return places;
    }

    /** Commits, and at times does not tell. */
    private static final class Forgetful extends JdbcTransactionManager {
        private final Random random;
        private boolean answering;

        private Forgetful(Random random) {
            super(DATA_SOURCE);
            this.random = random;
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            super.doCommit(status);
            if (!answering && (random.nextInt(6) == 0)) {
                throw new TransactionSystemException("no answer to the commit");
            }
        }
    }

    /** Of the items there are: one with a count of nothing has no row. */
    private static Map<UUID, Long> counts(Map<UUID, ItemEntity> rows) {
        final Map<UUID, Long> counts = new HashMap<>();
        rows.forEach((id, row) -> {
            if (row.count() > 0) {
                counts.put(id, row.count());
            }
        });
        return counts;
    }
}
