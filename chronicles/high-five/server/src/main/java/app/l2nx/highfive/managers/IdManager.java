/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Object ids for legacy callers: every id is a wire handle from the {@link IdentityRegistry}. A stored entity created
 * with {@link #getNextId()} gets its UUID when it is first saved.
 */
@Component
@SingleWriter
public class IdManager {
    private static IdManager instance;

    private final IdentityRegistry registry;

    public IdManager(IdentityRegistry registry) {
        this.registry = registry;
        instance = this;
    }

    public int getNextId() {
        WorldPartition.assertOwner();
        return registry.allocateTransient();
    }

    public void releaseId(int objectId) {
        WorldPartition.assertOwner();
        registry.release(objectId);
    }

    /** Only for the birth of an entity, see {@link IdentityRegistry#assignId}. */
    public UUID assignId(int objectId) {
        WorldPartition.assertOwner();
        return registry.assignId(objectId);
    }

    /** @return the UUID of a stored entity; empty for an entity never saved */
    public Optional<UUID> findId(int objectId) {
        WorldPartition.assertOwner();
        return registry.findId(objectId);
    }

    public int handleOf(UUID id) {
        WorldPartition.assertOwner();
        return registry.handleOf(id);
    }

    /**
     * The handle for an object built from the stored row of the entity. Another object of it may still be in the world and
     * release its handle later, so then this one gets a handle of its own.
     */
    public int handleOfNewObject(UUID id) {
        WorldPartition.assertOwner();
        final int handle = registry.handleOf(id);
        return (World.findObject(handle) == null) && (LiveItems.find(handle) == null)
                ? handle
                : registry.renewHandle(id);
    }

    public OptionalInt findHandle(UUID id) {
        WorldPartition.assertOwner();
        return registry.findHandle(id);
    }

    public int getAllocatedIdCount() {
        WorldPartition.assertOwner();
        return registry.allocatedCount();
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static IdManager getInstance() {
        WorldPartition.assertOwner();
        final IdManager current = instance;
        if (current == null) {
            throw new IllegalStateException("IdManager is used before the Spring context created it.");
        }
        return current;
    }
}
