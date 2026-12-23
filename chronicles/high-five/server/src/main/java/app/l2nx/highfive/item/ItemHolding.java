/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * What a loaded character holds besides its containers, for its write-behind: the items it dropped that still lie on
 * the ground, and the items it held that were destroyed, whose rows its next save deletes. An item that leaves the
 * character otherwise has another holder, and its row is left to that one.
 */
@SingleWriter
public final class ItemHolding {
    private final Supplier<UUID> characterId;
    private final Consumer<Item> beforeChange;
    // The destroyed item stays reachable for the version its row is deleted under; its handle is released already.
    private final Map<UUID, Item> destroyed = new HashMap<>();
    private final Set<GroundItem> dropped = Collections.newSetFromMap(new IdentityHashMap<>());

    /**
     * @param characterId the holding character, known once it is loaded
     * @param beforeChange gets a held item before what is stored of it changes
     */
    public ItemHolding(Supplier<UUID> characterId, Consumer<Item> beforeChange) {
        this.characterId = characterId;
        this.beforeChange = beforeChange;
    }

    public void beforeChange(Item item) {
        WorldPartition.assertOwner();
        beforeChange.accept(item);
    }

    /** {@code null} until the character is loaded. */
    public UUID characterId() {
        WorldPartition.assertOwner();
        return characterId.get();
    }

    /**
     * Links the saves of both ends of a move between holders, inside a move with everything else it touches: saved
     * apart, a crash between the saves keeps one end of the move without the other.
     *
     * @param from {@code null} for a container no loaded character holds, as {@code to}
     */
    public static void link(ItemHolding from, ItemHolding to) {
        WorldPartition.assertOwner();
        WorldPartition.writeBehind()
                .link(
                        Stream.of(from, to)
                                .filter(Objects::nonNull)
                                .map(ItemHolding::characterId)
                                .filter(Objects::nonNull)
                                .toList(),
                        List.of());
    }

    /**
     * Whether a pickup has to commit with where the item came from. A fresh drop has no holder and no row, so nothing
     * could come back after a crash: a move would only cost a save of everyone who gains.
     */
    public static boolean hasHolderOrRow(Item item) {
        WorldPartition.assertOwner();
        return (item.getHolder() != null) || item.hasPersistentId();
    }

    /** The ids of destroyed items; the character's items part forgets the ones it has no row of. */
    public Set<UUID> destroyed() {
        WorldPartition.assertOwner();
        return destroyed.keySet();
    }

    public Item destroyedItem(UUID itemId) {
        WorldPartition.assertOwner();
        return destroyed.get(itemId);
    }

    public void destroyed(Item item) {
        WorldPartition.assertOwner();
        if (item.hasPersistentId()) {
            destroyed.put(item.getPersistentId(), item);
        }
    }

    /** An item that is handed over is alive, back with its holder too. */
    void held(Item item) {
        WorldPartition.assertOwner();
        if (item.hasPersistentId()) {
            destroyed.remove(item.getPersistentId());
        }
    }

    public void dropped(GroundItem ground) {
        WorldPartition.assertOwner();
        dropped.add(ground);
    }

    /** The dropped items still on the ground under this holder; a picked up or decayed one is forgotten. */
    public List<Item> onGround() {
        WorldPartition.assertOwner();
        final List<Item> onGround = new ArrayList<>(dropped.size());
        for (Iterator<GroundItem> grounds = dropped.iterator(); grounds.hasNext(); ) {
            final GroundItem ground = grounds.next();
            if (ground.isSpawned() && (ground.item().getHolder() == this)) {
                onGround.add(ground.item());
            } else {
                grounds.remove();
            }
        }
        return onGround;
    }

    /** The character leaves memory: the items it dropped lie on without a holder. */
    public void release() {
        WorldPartition.assertOwner();
        for (Item item : onGround()) {
            item.setHolder(null);
        }
        dropped.clear();
    }
}
