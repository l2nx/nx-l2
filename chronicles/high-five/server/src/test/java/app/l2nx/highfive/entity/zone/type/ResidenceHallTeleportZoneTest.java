/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.type;

import static app.l2nx.highfive.entity.zone.ZoneTestObjects.player;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneTestObjects;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ResidenceHallTeleportZoneTest {
    private static final Duration A_MOMENT = Duration.ofMillis(5);
    private static final Duration UNTIL_JUST_BEFORE = Duration.ofSeconds(30).minus(A_MOMENT);

    private final List<Location> places = new ArrayList<>();

    private Player fighter(int objectId) {
        final Player fighter = player(objectId);
        doAnswer(call -> places.add(call.getArgument(0))).when(fighter).teleToLocation(any(Location.class), eq(false));
        return fighter;
    }

    @Nested
    class CheckTeleportTask {
        @Test
        void checkTeleportTask_shouldSendTheCampToOnePlace_inTurns() {
            final List<Player> camp = IntStream.range(268_600_101, 268_600_106)
                    .mapToObj(ResidenceHallTeleportZoneTest.this::fighter)
                    .toList();
            WorldLoopExtension.runInPass(() -> {
                final ResidenceHallTeleportZone zone = new ResidenceHallTeleportZone(70_601);
                zone.setZone(ZoneTestObjects.boxAroundOrigin());
                zone.addSpawn(1_000, 0, 0);
                zone.addSpawn(2_000, 0, 0);
                camp.forEach(zone::revalidateInZone);
                zone.checkTeleportTask();
            });
            WorldLoopExtension.passAfter(UNTIL_JUST_BEFORE);

            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.passAfter(A_MOMENT);
                assertThat(places).as("while another crowd has the time").isEmpty();

                others.end();
            }

            assertThat(places).hasSameSizeAs(camp).containsOnly(places.getFirst());
        }
    }
}
