/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.friend;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import java.util.Collection;
import java.util.function.IntConsumer;

/** The friends of one player, by handle: what is in memory of one side. {@link Friendships} makes and ends both. */
public final class FriendLists {
    private static final ComponentKey<FriendList> FRIENDS = ComponentKey.of(FriendList.class);

    private FriendLists() {}

    /** What was stored for a character. */
    public static void restore(Player player, Collection<Integer> handles) {
        final IntLinkedOpenHashSet friends = new IntLinkedOpenHashSet(handles);
        friends.remove(player.getObjectId());
        FRIENDS.attach(player, new FriendList(friends));
    }

    /** A copy, in the order they were added. */
    public static IntSet of(Player player) {
        final FriendList friends = FRIENDS.get(player);
        return friends == null ? IntSets.emptySet() : IntSets.unmodifiable(new IntLinkedOpenHashSet(friends.handles()));
    }

    public static boolean isFriend(Player player, int handle) {
        final FriendList friends = FRIENDS.get(player);
        return (friends != null) && friends.handles().contains(handle);
    }

    static int count(Player player) {
        final FriendList friends = FRIENDS.get(player);
        return friends == null ? 0 : friends.handles().size();
    }

    /** Without a copy: the action must not change the list. */
    public static void forEach(Player player, IntConsumer action) {
        final FriendList friends = FRIENDS.get(player);
        if (friends != null) {
            friends.handles().forEach(action);
        }
    }

    static void add(Player player, int handle) {
        if (FRIENDS.get(player) == null) {
            FRIENDS.attach(player, new FriendList(new IntLinkedOpenHashSet()));
        }
        FRIENDS.require(player).handles().add(handle);
    }

    /** From this list only: the friend was deleted, or {@link Friendships} takes the player off the other list too. */
    public static void remove(Player player, int handle) {
        final FriendList friends = FRIENDS.get(player);
        if (friends != null) {
            friends.handles().remove(handle);
        }
    }

    /** @param handles in the order they were added */
    private record FriendList(IntLinkedOpenHashSet handles) {}
}
