/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import java.util.List;
import org.junit.jupiter.api.Test;

class PackTest {
    private final Npc first = npc(1);
    private final Npc second = npc(2);
    private final Pack pack = new Pack();

    @Test
    void fell_shouldBeTrueOnce_withTheKillOfTheLast() {
        pack.add(List.of(first, second));

        assertThat(pack.fell(first)).as("one is left").isFalse();
        assertThat(pack.fell(second)).as("the last").isTrue();
        assertThat(pack.fell(second)).as("told again").isFalse();
    }

    @Test
    void fell_shouldWaitForTheKillOfEach_whenTheLastTwoAreDeadAlready() {
        pack.add(List.of(first, second));
        when(first.isDead()).thenReturn(true);
        when(second.isDead()).thenReturn(true);

        assertThat(pack.fell(first)).isFalse();
        assertThat(pack.fell(second)).isTrue();
    }

    @Test
    void fell_shouldNotCountAStranger() {
        pack.add(List.of(first));

        assertThat(pack.fell(second)).isFalse();
        assertThat(pack.fell(first)).isTrue();
    }

    @Test
    void add_shouldJoinThoseWhoStandAlready() {
        pack.add(List.of(first));
        pack.add(List.of(second));

        assertThat(pack.fell(first)).isFalse();
        assertThat(pack.fell(second)).isTrue();
    }

    @Test
    void standing_shouldHoldThoseWhoseKillHasNotBeenTold() {
        pack.add(List.of(first, second));
        when(second.isDead()).thenReturn(true);
        final List<Integer> atFirst = pack.standing();

        pack.fell(first);
        assertThat(pack.standing()).containsExactly(2);
        pack.fell(second);

        assertThat(pack.standing()).isEmpty();
        assertThat(atFirst).as("a copy").containsExactlyInAnyOrder(1, 2);
    }

    private static Npc npc(int objectId) {
        final Npc npc = mock(Npc.class);
        when(npc.getObjectId()).thenReturn(objectId);
        return npc;
    }
}
