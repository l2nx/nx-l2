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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@SingleWriter
@RequiredArgsConstructor
public class TransmogManager {
    private final CharacterTransmogRepository transmogRepository;
    private final BackgroundQueries queries;

    /**
     * Stores the unlocks off the loop until it commits; the ones already stored stay as they are. The write holds the
     * account's in-flight mark, so a character load of the account waits and reads the unlocks.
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
        queries.runUntilCommitted(
                "Transmog unlocks " + unlocks + " of account " + accountId,
                () -> {
                    transmogRepository.addForAccount(accountId, unlocks);
                    return accountId;
                },
                WorldPartition::offer,
                inFlight::end,
                refused -> inFlight.end(accountId));
    }
}
