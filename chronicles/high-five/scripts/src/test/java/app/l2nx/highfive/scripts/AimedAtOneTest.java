/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ai.bosses.Frintezza.LastImperialTomb;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** A skill with one target works on the NPC it is aimed at. */
// The constructor registers the script with the engine; the mock runs the real handlers without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AimedAtOneTest {
    private static final int PORTRAIT = 29_048;

    private final Player caster = mock(Player.class);
    private final Attackable aimedAt = mock(Attackable.class);
    private final Attackable witness = mock(Attackable.class);

    @Test
    void dewdropOfDestruction_shouldEndThePortraitItIsAimedAt() {
        show(mock(LastImperialTomb.class, CALLS_REAL_METHODS), PORTRAIT, 2_276);

        verify(aimedAt).doDie(caster);
        verify(witness, never()).doDie(any());
    }

    private void show(Quest script, int npcId, int skillId) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(skillId);
        when(skill.getLevel()).thenReturn(1);
        final List<WorldObject> targets = List.of(aimedAt);
        WorldLoopExtension.runInPass(() -> {
            for (Attackable npc : List.of(witness, aimedAt)) {
                when(npc.getId()).thenReturn(npcId);
                when(npc.isAttackable()).thenReturn(true);
                when(npc.asAttackable()).thenReturn(npc);
                script.onSkillSee(npc, caster, skill, targets, false);
            }
        });
    }
}
