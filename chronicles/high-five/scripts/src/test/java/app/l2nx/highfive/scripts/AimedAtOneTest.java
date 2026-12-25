/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.LevelUpCrystalData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ai.areas.Gracia.AI.StarStones;
import app.l2nx.highfive.scripts.ai.bosses.Frintezza.LastImperialTomb;
import app.l2nx.highfive.scripts.quests.Q00350_EnhanceYourWeapon.Q00350_EnhanceYourWeapon;
import app.l2nx.highfive.scripts.quests.Q10274_CollectingInTheAir.Q10274_CollectingInTheAir;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** A skill with one target works on the NPC it is aimed at. */
// The constructor registers the script with the engine; the mock runs the real handlers without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AimedAtOneTest {
    private static final int RED_STAR_STONE = 18_684;
    private static final int PORTRAIT = 29_048;
    private static final int SOUL_MONSTER = 20_583;

    private final Player caster = mock(Player.class);
    private final Attackable aimedAt = mock(Attackable.class);
    private final Attackable witness = mock(Attackable.class);

    @Test
    void starStoneGathering_shouldTakeTheStoneItIsAimedAt() {
        try (MockedStatic<Quest> quests = mockStatic(Quest.class)) {
            // No stone for the gatherer: it is about which one goes.
            quests.when(() -> Quest.getRandom(anyInt())).thenReturn(99);
            show(mock(StarStones.class, CALLS_REAL_METHODS), RED_STAR_STONE, 932);
        }

        verify(aimedAt).deleteMe();
        verify(witness, never()).deleteMe();
    }

    @Test
    void dewdropOfDestruction_shouldEndThePortraitItIsAimedAt() {
        show(mock(LastImperialTomb.class, CALLS_REAL_METHODS), PORTRAIT, 2_276);

        verify(aimedAt).doDie(caster);
        verify(witness, never()).doDie(any());
    }

    @Test
    void soulCrystal_shouldAbsorbTheMonsterItIsAimedAt() {
        final LevelUpCrystalData crystals = mock(LevelUpCrystalData.class);
        when(crystals.getNpcsSoulInfo()).thenReturn(Map.of(SOUL_MONSTER, Map.of()));
        try (MockedStatic<LevelUpCrystalData> data = mockStatic(LevelUpCrystalData.class)) {
            data.when(LevelUpCrystalData::getInstance).thenReturn(crystals);
            show(mock(Q00350_EnhanceYourWeapon.class, CALLS_REAL_METHODS), SOUL_MONSTER, 2_096);
        }

        verify(aimedAt).addAbsorber(caster);
        verify(witness, never()).addAbsorber(any());
    }

    @Test
    void collectingInTheAir_shouldTakeTheStoneItIsAimedAt() {
        final QuestState started = mock(QuestState.class);
        when(started.isStarted()).thenReturn(true);
        when(started.isCond(1)).thenReturn(true);
        final Q10274_CollectingInTheAir quest = mock(Q10274_CollectingInTheAir.class, CALLS_REAL_METHODS);
        doReturn(started).when(quest).getQuestState(any(), anyBoolean());
        try (MockedStatic<Quest> _ = mockStatic(Quest.class)) {
            show(quest, RED_STAR_STONE, 2_630);
        }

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
