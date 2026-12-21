/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterTransmogRepository;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class TransmogManager {
    private static TransmogManager instance;

    private final CharacterTransmogRepository transmogRepository;
    private final BackgroundQueries queries;

    public TransmogManager(CharacterTransmogRepository transmogRepository, BackgroundQueries queries) {
        this.transmogRepository = transmogRepository;
        this.queries = queries;
        instance = this;
    }

    /**
     * Stores the unlocks off the loop; the ones already stored stay as they are. The write holds the account's
     * in-flight mark, so a character load of the account waits and reads the unlocks.
     */
    public void addForAccount(UUID accountId, Collection<Integer> itemTemplateIds) {
        WorldPartition.assertOwner();
        add(accountId, List.copyOf(itemTemplateIds));
    }

    private void add(UUID accountId, List<Integer> unlocks) {
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        if (!inFlight.tryBegin(accountId)) {
            inFlight.whenIdle(accountId, () -> add(accountId, unlocks));
            return;
        }
        queries.run(
                () -> {
                    transmogRepository.addForAccount(accountId, unlocks);
                    return accountId;
                },
                WorldPartition::offer,
                inFlight::end,
                failure -> {
                    log.error("Transmog unlocks of account {} not stored", accountId, failure);
                    inFlight.end(accountId);
                });
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static TransmogManager getInstance() {
        WorldPartition.assertOwner();
        final TransmogManager current = instance;
        if (current == null) {
            throw new IllegalStateException("TransmogManager is used before the Spring context created it.");
        }
        return current;
    }
}
