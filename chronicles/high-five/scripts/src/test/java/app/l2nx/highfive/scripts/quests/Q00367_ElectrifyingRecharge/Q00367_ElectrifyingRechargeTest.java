/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00367_ElectrifyingRecharge;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00367_ElectrifyingRechargeTest {
    private final Skill thunderStorm = mock(Skill.class);
    private final Npc monster = mock(Npc.class);
    private final Player attacker = mock(Player.class);
    private final QuestState started = mock(QuestState.class);

    /** The script used to give the cast no targets: it failed, and what a hit does to the lamp never came. */
    @Test
    void onAttack_shouldLetTheMonsterChooseWhomTheThunderStormHits() {
        final Q00367_ElectrifyingRecharge quest = questWithSkill();
        when(monster.getCurrentMp()).thenReturn(100.0);
        when(monster.getCurrentHp()).thenReturn(100.0);
        when(attacker.getInventory()).thenReturn(mock(PlayerInventory.class));
        when(started.isStarted()).thenReturn(true);
        when(quest.getQuestState(attacker, false)).thenReturn(started);

        WorldLoopExtension.runInPass(() -> quest.onAttack(monster, attacker, 1, false));

        verify(monster).doCast(thunderStorm);
    }

    // The class reads its skill when it is loaded.
    private Q00367_ElectrifyingRecharge questWithSkill() {
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(anyInt(), anyInt())).thenReturn(thunderStorm);
        try (MockedStatic<SkillData> statics = mockStatic(SkillData.class)) {
            statics.when(SkillData::getInstance).thenReturn(skills);
            return mock(Q00367_ElectrifyingRecharge.class, CALLS_REAL_METHODS);
        }
    }
}
