/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.UnheldRow;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.shop.repository.PrimeShopTransaction;
import app.l2nx.highfive.shop.repository.PrimeShopTransactionRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

@Component
@SingleWriter
public class PrimeShopManager {
    private static final String PURCHASES = "prime-shop-purchases";

    private static PrimeShopManager instance;

    private final PrimeShopTransactionRepository transactionRepository;
    private final BackgroundQueries queries;
    private final IdManager ids;
    // Purchases not committed yet, by the mark that holds the reads back.
    private final Map<UUID, Integer> uncommitted = new HashMap<>();

    public PrimeShopManager(
            PrimeShopTransactionRepository transactionRepository, BackgroundQueries queries, IdManager ids) {
        this.transactionRepository = transactionRepository;
        this.queries = queries;
        this.ids = ids;
        instance = this;
    }

    /**
     * Inside a move the purchase commits with what was paid for it, and reads of the character's purchases wait for the
     * commit. The row is fixed here: a retry may run after the handle names another character.
     */
    public void recordPurchase(int characterId, int productId, int count) {
        WorldPartition.assertOwner();
        final PrimeShopTransaction purchase = PrimeShopTransaction.builder()
                .id(EntityIds.next())
                .characterId(ids.findId(characterId).orElseThrow())
                .productId(productId)
                .quantity(count)
                .purchasedAt(ClockBridge.wallClock().instant())
                .build();
        final UUID purchases = purchasesOf(characterId);
        if (uncommitted.merge(purchases, 1, Integer::sum) == 1) {
            WorldPartition.inFlightAggregates().tryBegin(purchases);
        }
        final UnheldRow row = new UnheldRow() {
            @Override
            public UUID id() {
                return purchase.id();
            }

            // Nothing to reconcile: the insert leaves a purchase stored by a commit whose answer was lost as it is.
            @Override
            public Write freeze(boolean reconcile) {
                final Runnable done = () -> committed(purchases);
                return new Refusable<>(
                        purchase,
                        row -> {
                            transactionRepository.insert(row);
                            return done;
                        },
                        List::of,
                        done);
            }
        };
        WorldPartition.writeBehind().link(List.of(), List.of(row));
    }

    private void committed(UUID purchases) {
        if (uncommitted.merge(purchases, -1, Integer::sum) == 0) {
            uncommitted.remove(purchases);
            WorldPartition.inFlightAggregates().end(purchases);
        }
    }

    /**
     * Reads after the purchases recorded before.
     *
     * @param onRead on the world loop: the product ids of the character's purchases, the latest first
     */
    public void findPurchasedProductIds(int characterId, Consumer<List<Integer>> onRead) {
        WorldPartition.assertOwner();
        WorldPartition.inFlightAggregates()
                .whenIdle(
                        purchasesOf(characterId),
                        () -> queries.run(
                                () -> transactionRepository.findProductIds(characterId),
                                WorldPartition::offer,
                                onRead));
    }

    // The character's own mark is left to its saves and value transactions, which a purchase row must not delay.
    private static UUID purchasesOf(int characterId) {
        return AggregateIds.named(PURCHASES, characterId);
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static PrimeShopManager getInstance() {
        WorldPartition.assertOwner();
        final PrimeShopManager current = instance;
        if (current == null) {
            throw new IllegalStateException("PrimeShopManager is used before the Spring context created it.");
        }
        return current;
    }
}
