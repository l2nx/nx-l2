/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.options;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.skill.Cooldown;
import app.l2nx.highfive.skill.Cooldowns;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class OptionsTest {
    @Test
    void apply_shouldGoOnWithTheCooldownOfItsSkill(ManualGameClock clock) {
        final Player player = mock(Player.class);
        final Skill skill = mock(Skill.class);
        when(skill.isActive()).thenReturn(true);
        final Options options = new Options(1);
        options.setActiveSkill(skill);
        final Cooldown before = WorldLoopExtension.callInPass(() -> {
            Cooldowns.start(player, skill, 60_000);
            return Cooldowns.of(player, skill);
        });
        clock.advance(Duration.ofSeconds(10));

        final Cooldown actual = WorldLoopExtension.callInPass(() -> {
            options.apply(player);
            return Cooldowns.of(player, skill);
        });

        assertThat(actual).isEqualTo(before);
    }
}
