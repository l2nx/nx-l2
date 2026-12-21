/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.PrimeShopTransactionRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class PrimeShopManager {
    private static final String PURCHASES = "prime-shop-purchases";

    private static PrimeShopManager instance;

    private final PrimeShopTransactionRepository transactionRepository;
    private final BackgroundQueries queries;

    public PrimeShopManager(PrimeShopTransactionRepository transactionRepository, BackgroundQueries queries) {
        this.transactionRepository = transactionRepository;
        this.queries = queries;
        instance = this;
    }

    public void recordPurchase(int characterId, int productId, int count) {
        WorldPartition.assertOwner();
        insert(characterId, productId, count, ClockBridge.wallClock().instant());
    }

    private void insert(int characterId, int productId, int count, Instant purchasedAt) {
        final UUID purchases = purchasesOf(characterId);
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        if (!inFlight.tryBegin(purchases)) {
            inFlight.whenIdle(purchases, () -> insert(characterId, productId, count, purchasedAt));
            return;
        }
        queries.run(
                () -> {
                    transactionRepository.insert(characterId, productId, count, purchasedAt);
                    return purchases;
                },
                WorldPartition::offer,
                inFlight::end,
                failure -> {
                    log.error("Prime shop purchase of character {} not recorded", characterId, failure);
                    inFlight.end(purchases);
                });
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
