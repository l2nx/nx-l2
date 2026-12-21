/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.PrimeShopTransactionRepository;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
@SingleWriter
public class PrimeShopManager {
    private static PrimeShopManager instance;

    private final PrimeShopTransactionRepository transactionRepository;

    public PrimeShopManager(PrimeShopTransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
        instance = this;
    }

    public void recordPurchase(int characterId, int productId, int count) {
        WorldPartition.assertOwner();
        transactionRepository.insert(
                characterId, productId, count, ClockBridge.wallClock().instant());
    }

    public List<Integer> findPurchasedProductIds(int characterId) {
        WorldPartition.assertOwner();
        return transactionRepository.findProductIds(characterId);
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
