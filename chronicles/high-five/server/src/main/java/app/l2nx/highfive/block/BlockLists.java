/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.block;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import java.util.Collection;
import java.util.function.IntConsumer;

/** Whom a player does not want to hear, by handle. {@link Blocks} changes it for the player. */
public final class BlockLists {
    private static final ComponentKey<BlockList> BLOCKED = ComponentKey.of(BlockList.class);
    private static final ComponentKey<MessageRefusal> REFUSAL = ComponentKey.of(MessageRefusal.class);
    private static final ComponentKey<HeardOf> HEARD_OF = ComponentKey.of(HeardOf.class);

    private BlockLists() {}

    /** What was stored for a character. */
    public static void restore(Player player, Collection<Integer> handles) {
        BLOCKED.attach(player, new BlockList(new IntLinkedOpenHashSet(handles)));
    }

    /** The other one is on the list, or the player refuses the messages of everybody. */
    public static boolean isBlocked(Player player, int handle) {
        return refusesAll(player) || isListed(player, handle);
    }

    public static boolean isBlocked(Player player, Player other) {
        return isBlocked(player, other.getObjectId());
    }

    public static boolean refusesAll(Player player) {
        return REFUSAL.get(player) != null;
    }

    public static void refuseAll(Player player, boolean refuses) {
        if (refuses) {
            REFUSAL.attach(player, new MessageRefusal());
        } else {
            REFUSAL.detach(player);
        }
        player.refreshStatusIcons();
    }

    /** A copy, in the order they were blocked. */
    public static IntSet of(Player player) {
        final BlockList blocked = BLOCKED.get(player);
        return blocked == null ? IntSets.emptySet() : IntSets.unmodifiable(new IntLinkedOpenHashSet(blocked.handles()));
    }

    /** Without a copy: the action must not change the list. */
    public static void forEach(Player player, IntConsumer action) {
        final BlockList blocked = BLOCKED.get(player);
        if (blocked != null) {
            blocked.handles().forEach(action);
        }
    }

    static boolean isListed(Player player, int handle) {
        final BlockList blocked = BLOCKED.get(player);
        return (blocked != null) && blocked.handles().contains(handle);
    }

    static void add(Player player, int handle) {
        if (BLOCKED.get(player) == null) {
            BLOCKED.attach(player, new BlockList(new IntLinkedOpenHashSet()));
        }
        BLOCKED.require(player).handles().add(handle);
    }

    /** Without a message: {@link Blocks} tells the player, a deleted character goes in silence. */
    public static void remove(Player player, int handle) {
        final BlockList blocked = BLOCKED.get(player);
        if (blocked != null) {
            blocked.handles().remove(handle);
        }
    }

    /**
     * Whether the player is to be told that somebody has blocked them: once for each while they are in the game, or whoever
     * blocks and unblocks in turn would flood them.
     */
    static boolean hearsOfBlock(Player player, int by) {
        if (isBlocked(player, by)) {
            return false;
        }
        if (HEARD_OF.get(player) == null) {
            HEARD_OF.attach(player, new HeardOf(new IntOpenHashSet()));
        }
        return HEARD_OF.require(player).blockers().add(by);
    }

    /** @param handles in the order they were blocked */
    private record BlockList(IntLinkedOpenHashSet handles) {}

    /** @param blockers who have blocked the player, as they were told */
    private record HeardOf(IntSet blockers) {}

    /** The player refuses the messages and the requests of everybody until they take it back or leave the game. */
    private record MessageRefusal() {}
}
