/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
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
class SkillChannelizedTest {
    private static final int SKILL_ID = 1_000;
    private static final int OTHER_SKILL_ID = 1_001;

    @Nested
    class AbortChannelization {
        @Test
        void abortChannelization_shouldAbortEveryChannelizer_whenAnAbortStopsItsChanneling() {
            final SkillChannelized channelized = new SkillChannelized();
            final Creature first = channelizer(channelized, 3, SKILL_ID);
            final Creature second = channelizer(channelized, 1, SKILL_ID);
            final Creature other = channelizer(channelized, 2, OTHER_SKILL_ID);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                channelized.addChannelizer(SKILL_ID, first);
                channelized.addChannelizer(SKILL_ID, second);
                channelized.addChannelizer(OTHER_SKILL_ID, other);
                channelized.abortChannelization();
                return channelized.isChannelized();
            });

            List.of(first, second, other)
                    .forEach(channelizer -> verify(channelizer).abortCast());
            assertThat(actual).isFalse();
        }
    }

    // Aborting the cast stops the channeling, which takes the channelizer off the channelized creature.
    private static Creature channelizer(SkillChannelized channelized, int objectId, int skillId) {
        final Creature channelizer = mock(Creature.class);
        when(channelizer.getObjectId()).thenReturn(objectId);
        doAnswer(_ -> {
                    channelized.removeChannelizer(skillId, channelizer);
                    return null;
                })
                .when(channelizer)
                .abortCast();
        return channelizer;
    }
}
