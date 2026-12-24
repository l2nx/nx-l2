/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.vehicle.repository.AirshipLicensesAggregate;
import app.l2nx.highfive.vehicle.repository.AirshipRepository;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class AirShipManagerTest {
    private static final int CLAN = 268_200_001;

    @Nested
    class RegisterLicense {
        @Test
        void registerLicense_shouldCommitWithTheMoveThatTakesTheLicence() {
            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                final AirShipManager manager =
                        new AirShipManager(mock(AirshipRepository.class), mock(JdbcAggregateOperations.class));
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().join(EntityIds.next());
                    manager.registerLicense(CLAN);
                });
                return List.of(
                        manager.hasAirShipLicense(CLAN),
                        WorldPartition.writeBehind().isLinked(AggregateIds.named(AirshipLicensesAggregate.TYPE)));
            });

            assertThat(actual).containsExactly(true, true);
        }
    }
}
