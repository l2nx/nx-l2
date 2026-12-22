/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanMembershipsTest {
    private final Player player = WorldTestObjects.player(1);

    @Test
    void everyAnswer_shouldBeZero_withoutAClan() {
        final List<Integer> actual = WorldLoopExtension.callInPass(() -> List.of(
                ClanMemberships.subunitOf(player),
                ClanMemberships.rankOf(player),
                ClanMemberships.apprenticeIdOf(player),
                ClanMemberships.sponsorIdOf(player)));

        assertThat(actual).containsExactly(0, 0, 0, 0);
    }
}
