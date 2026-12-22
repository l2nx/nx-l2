/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.friend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FriendListsTest {
    private static final int PLAYER = 5;

    private final Player player = mock(Player.class);

    @Test
    void of_shouldBeAReadOnlyCopyInTheOrderTheyWereAdded() {
        final Set<Integer> actual = WorldLoopExtension.callInPass(() -> {
            FriendLists.restore(player, List.of(30, 10));
            FriendLists.add(player, 20);
            final Set<Integer> friends = FriendLists.of(player);
            FriendLists.remove(player, 10);
            return friends;
        });

        assertThat(actual).containsExactly(30, 10, 20);
        assertThatThrownBy(() -> actual.add(40)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void restore_shouldLeaveThePlayerOutOfTheirOwnFriends() {
        when(player.getObjectId()).thenReturn(PLAYER);

        final Set<Integer> actual = WorldLoopExtension.callInPass(() -> {
            FriendLists.restore(player, List.of(PLAYER, 7));
            return FriendLists.of(player);
        });

        assertThat(actual).containsExactly(7);
    }

    @Test
    void player_shouldHaveNoFriends_beforeAnyWereStored() {
        final List<Object> actual = WorldLoopExtension.callInPass(
                () -> List.of(FriendLists.count(player), FriendLists.isFriend(player, 7), FriendLists.of(player)));

        assertThat(actual).containsExactly(0, false, Set.of());
    }
}
