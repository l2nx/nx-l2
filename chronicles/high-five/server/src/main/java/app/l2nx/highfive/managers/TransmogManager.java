/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterTransmogRepository;
import java.util.Collection;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
@SingleWriter
public class TransmogManager {
    private static TransmogManager instance;

    private final CharacterTransmogRepository transmogRepository;

    public TransmogManager(CharacterTransmogRepository transmogRepository) {
        this.transmogRepository = transmogRepository;
        instance = this;
    }

    /**
     * Stores the unlocks; the ones already stored stay as they are.
     */
    public void addForAccount(UUID accountId, Collection<Integer> itemTemplateIds) {
        WorldPartition.assertOwner();
        transmogRepository.addForAccount(accountId, itemTemplateIds);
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
