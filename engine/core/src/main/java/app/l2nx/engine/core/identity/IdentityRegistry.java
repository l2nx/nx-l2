/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.identity;

import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Maps the persistent UUID of a stored entity to the wire handle game code works with; an entity keeps its
 * handle until destroyed. Objects never stored (NPCs, doors) take {@link #allocateTransient()} and have no UUID.
 */
public final class IdentityRegistry {
    private final WireHandleAllocator allocator;
    private final Map<UUID, Integer> handles;
    private final Map<Integer, UUID> ids;

    public IdentityRegistry(WireHandleAllocator allocator) {
        this(allocator, 16);
    }

    /**
     * @param expected so many entities fit without a resize, which would hold the thread that adds one: about 100 ms at
     *     a million, 600 at three
     */
    public IdentityRegistry(WireHandleAllocator allocator, int expected) {
        this.allocator = allocator;
        // With the load factor given it takes no more than the expected entities need, without it half as much again.
        handles = new ConcurrentHashMap<>(expected, 0.75f);
        ids = new ConcurrentHashMap<>(expected, 0.75f);
    }

    public int handleOf(UUID id) {
        return handles.computeIfAbsent(id, key -> {
            final int handle = allocator.allocate();
            ids.put(handle, key);
            return handle;
        });
    }

    /**
     * Gives the entity a new handle, for a second object of it while the first one still has the old handle. The old
     * handle keeps resolving to the UUID until it is released.
     */
    public int renewHandle(UUID id) {
        final int handle = allocator.allocate();
        ids.put(handle, id);
        handles.put(id, handle);
        return handle;
    }

    /**
     * Only for the birth of an entity: a handle released meanwhile would get a UUID that names no row. An entity keeps
     * the answer; who refers to another one asks {@link #findId}.
     */
    public UUID assignId(int handle) {
        final UUID existing = ids.get(handle);
        if (existing != null) {
            return existing;
        }

        final UUID created = EntityIds.next();
        final UUID raced = ids.putIfAbsent(handle, created);
        if (raced != null) {
            return raced;
        }
        handles.put(created, handle);
        return created;
    }

    public Optional<UUID> findId(int handle) {
        return Optional.ofNullable(ids.get(handle));
    }

    public OptionalInt findHandle(UUID id) {
        final Integer handle = handles.get(id);
        return handle == null ? OptionalInt.empty() : OptionalInt.of(handle);
    }

    public int allocateTransient() {
        return allocator.allocate();
    }

    /**
     * Releases the handle of an object that left the world for good; the handle returns to the pool after a quarantine.
     */
    public void release(int handle) {
        final UUID id = ids.remove(handle);
        if (id != null) {
            // Unless the entity has a newer handle.
            handles.remove(id, handle);
        }
        allocator.release(handle);
    }

    public int allocatedCount() {
        return allocator.allocatedCount();
    }
}
