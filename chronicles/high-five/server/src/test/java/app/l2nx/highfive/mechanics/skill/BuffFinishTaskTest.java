/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class BuffFinishTaskTest {
    private static final int BUFFS = 16;

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final EffectList effects = mock(EffectList.class);

    @Nested
    class AddBuffInfo {
        @Test
        void addBuffInfo_shouldEndExpiredBuffsInTheOrderTheyWereAdded() {
            final BuffFinishTask task = new BuffFinishTask();
            final List<BuffInfo> expected = new ArrayList<>();
            for (int i = 0; i < BUFFS; i++) {
                expected.add(expiredBuff());
            }

            WorldLoopExtension.runInPass(() -> expected.forEach(task::addBuffInfo));
            endDueBuffs();

            final InOrder order = inOrder(effects);
            for (BuffInfo info : expected) {
                order.verify(effects).remove(SkillFinishType.NORMAL, info);
            }
        }
    }

    @Nested
    class Start {
        @Test
        void start_shouldEndExpiredBuffs_whenStoppedBefore() {
            final BuffFinishTask task = new BuffFinishTask();
            final BuffInfo info = expiredBuff();

            WorldLoopExtension.runInPass(() -> {
                task.addBuffInfo(info);
                task.stop();
                task.start();
            });
            endDueBuffs();

            verify(effects).remove(SkillFinishType.NORMAL, info);
        }
    }

    // The walk finds the expired buffs on its tick and ends each of them in a task of the next pass.
    private static void endDueBuffs() {
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));
    }

    private BuffInfo expiredBuff() {
        final Creature effected = mock(Creature.class);
        when(effected.getEffectList()).thenReturn(effects);
        final BuffInfo info = mock(BuffInfo.class);
        when(info.getEffected()).thenReturn(effected);
        when(info.isExpired()).thenReturn(true);
        return info;
    }
}
