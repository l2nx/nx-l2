/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.entity.clan.ClanPrivileges;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.clan.model.RankPrivilege;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanRanksTest {
    private static final int RIGHTS = 0b1011;
    private static final UUID CLAN = EntityIds.next();

    private final ClanRanks ranks = new ClanRanks();

    private List<RankPrivilege> rowsAfter(Runnable change) {
        return WorldLoopExtension.callInPass(() -> {
            change.run();
            return ranks.getRows(CLAN);
        });
    }

    @ParameterizedTest(name = "rank {0}")
    @ValueSource(ints = {1, 5, 9})
    void setRights_shouldGiveTheRankARow(int rank) {
        assertThat(rowsAfter(() -> ranks.setRights(rank, RIGHTS)))
                .containsExactly(RankPrivilege.builder()
                        .id(new RankPrivilege.Key(CLAN, rank))
                        .privilegeMask(RIGHTS)
                        .build());
    }

    @Test
    void setRights_shouldLeaveNoRow_whenTheRightsAreTakenAway() {
        assertThat(rowsAfter(() -> {
                    ranks.setRights(5, RIGHTS);
                    ranks.setRights(5, 0);
                }))
                .isEmpty();
        assertThat(WorldLoopExtension.callInPass(() -> ranks.getRights(5))).isEqualTo(ClanPrivileges.NONE);
    }
}
