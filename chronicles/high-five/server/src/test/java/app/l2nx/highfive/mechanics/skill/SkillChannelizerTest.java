/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SkillChannelizerTest {
    private static final int SKILL_ID = 1_000;

    @Nested
    class Retarget {
        @Test
        void retarget_shouldReleaseATarget_whenItLeftTheArea() {
            final Creature caster = creature(1);
            final Creature stays = creature(2);
            final Creature leaves = creature(3);

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                final SkillChannelizer channelizer = new SkillChannelizer(caster);
                channelizer.retarget(SKILL_ID, List.of(stays, leaves));
                channelizer.retarget(SKILL_ID, List.of(stays));
                return List.of(
                        stays.getSkillChannelized().isChannelized(),
                        leaves.getSkillChannelized().isChannelized());
            });

            assertThat(actual).containsExactly(true, false);
        }

        @Test
        void retarget_shouldReleaseEveryTarget_whenNoneIsLeft() {
            final Creature caster = creature(1);
            final Creature leaves = creature(2);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final SkillChannelizer channelizer = new SkillChannelizer(caster);
                channelizer.retarget(SKILL_ID, List.of(leaves));
                channelizer.retarget(SKILL_ID, List.of());
                return leaves.getSkillChannelized().isChannelized();
            });

            assertThat(actual).isFalse();
        }
    }

    private static Creature creature(int objectId) {
        final Creature creature = mock(Creature.class);
        final SkillChannelized channelized = new SkillChannelized();
        when(creature.getObjectId()).thenReturn(objectId);
        when(creature.getSkillChannelized()).thenReturn(channelized);
        return creature;
    }
}
