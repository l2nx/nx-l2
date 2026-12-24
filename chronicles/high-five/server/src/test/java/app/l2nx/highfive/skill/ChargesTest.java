/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class ChargesTest {
    private final Player player = mock(Player.class);

    @BeforeEach
    void gather() {
        WorldLoopExtension.runInPass(() -> {
            Charges.add(player, 2, 8);
            Souls.add(player, 3);
        });
        clearInvocations(player);
    }

    @Test
    void spend_shouldTakeNothing_ofWhoHasFewer() {
        WorldLoopExtension.runInPass(() -> Charges.spend(player, 3));

        assertThat(charges()).isEqualTo(2);
        verifyNoInteractions(player);
    }

    @Test
    void spend_shouldTakeAllSouls_ofWhoHasFewer() {
        final Skill skill = mock(Skill.class);
        when(skill.getMaxSoulConsumeCount()).thenReturn(5);

        WorldLoopExtension.runInPass(() -> Souls.spend(player, skill));

        assertThat(souls()).isZero();
        verify(player).showStatusIcons();
    }

    @Test
    void clear_shouldLeaveTheOtherKind_andShowIt() {
        WorldLoopExtension.runInPass(() -> Charges.clear(player));

        assertThat(charges()).isZero();
        assertThat(souls()).isEqualTo(3);
        verify(player).showStatusIcons();
    }

    @Test
    void drop_shouldTellNobody_alsoWhenTheTimeWouldBeOver() {
        WorldLoopExtension.runInPass(() -> {
            Charges.drop(player);
            Souls.drop(player);
        });
        WorldLoopExtension.passAfter(Duration.ofMinutes(11));

        assertThat(charges()).isZero();
        assertThat(souls()).isZero();
        verifyNoInteractions(player);
    }

    private int charges() {
        return WorldLoopExtension.callInPass(() -> Charges.of(player));
    }

    private int souls() {
        return WorldLoopExtension.callInPass(() -> Souls.of(player));
    }
}
