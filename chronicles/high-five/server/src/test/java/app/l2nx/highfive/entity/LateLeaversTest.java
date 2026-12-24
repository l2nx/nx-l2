/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class LateLeaversTest {
    private static final String SIEGE = "siege";

    private final Player late = WorldTestObjects.player(268_439_401);
    private final Player present = WorldTestObjects.player(268_439_402);
    private final Set<Player> inside = new HashSet<>();
    private final List<String> sent = new ArrayList<>();

    @BeforeEach
    void enter() {
        when(late.isTeleporting()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> World.setLoading(late, true));
    }

    @AfterEach
    void leave() {
        WorldLoopExtension.runInPass(() -> World.setLoading(late, false));
    }

    private void expect(String occasion, String town) {
        WorldLoopExtension.runInPass(
                () -> LateLeavers.expect(occasion, inside::contains, player -> sent.add(town + player.getObjectId())));
    }

    private void arrive(Player player) {
        when(player.isTeleporting()).thenReturn(false);
        WorldLoopExtension.runInPass(() -> LateLeavers.arrived(player));
    }

    @Test
    void lateOne_shouldBeSentAwayOnce_whenItHasComeInside() {
        expect(SIEGE, "town");
        inside.addAll(List.of(late, present));

        arrive(late);
        arrive(late);
        arrive(present);

        assertThat(sent).containsExactly("town" + late.getObjectId());
    }

    @Test
    void lateOne_shouldStay_whenItHasGoneElsewhere() {
        expect(SIEGE, "town");
        arrive(late);
        inside.add(late);

        arrive(late);

        assertThat(sent).as("asked once, on its arrival").isEmpty();
    }

    @Test
    void laterOrder_shouldReplaceTheOneOfTheSameOccasionOnly() {
        expect(SIEGE, "first");
        expect("lair", "second");
        expect(SIEGE, "third");
        inside.add(late);

        arrive(late);

        assertThat(sent).containsExactly("third" + late.getObjectId(), "second" + late.getObjectId());
    }
}
