/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.PrimeShopTransactionRepository;
import app.l2nx.highfive.repository.item.model.PrimeShopTransaction;
import java.util.List;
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

    public PrimeShopManager(
            PrimeShopTransactionRepository transactionRepository, BackgroundQueries queries, IdManager ids) {
        this.transactionRepository = transactionRepository;
        this.queries = queries;
        this.ids = ids;
        instance = this;
    }

    /**
     * The purchase is written until it commits, and the reads of the character's purchases wait for it. The row is
     * fixed here, so a retry minutes later stores the character that bought, whatever its handle names by then.
     */
    public void recordPurchase(int characterId, int productId, int count) {
        WorldPartition.assertOwner();
        insert(
                characterId,
                PrimeShopTransaction.builder()
                        .id(EntityIds.next())
                        .characterId(ids.findId(characterId).orElseThrow())
                        .productId(productId)
                        .quantity(count)
                        .purchasedAt(ClockBridge.wallClock().instant())
                        .build());
    }

    private void insert(int characterId, PrimeShopTransaction purchase) {
        final UUID purchases = purchasesOf(characterId);
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        if (!inFlight.tryBegin(purchases)) {
            inFlight.whenIdle(purchases, () -> insert(characterId, purchase));
            return;
        }
        queries.runUntilCommitted(
                "Prime shop purchase " + purchase.id() + " of character " + purchase.characterId(),
                () -> {
                    transactionRepository.insert(purchase);
                    return purchases;
                },
                WorldPartition::offer,
                inFlight::end,
                refused -> inFlight.end(purchases));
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
