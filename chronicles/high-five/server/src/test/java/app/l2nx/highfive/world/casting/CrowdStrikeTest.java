/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.casting;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.combat.Death;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** What strikes all who stand somewhere at once. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CrowdStrikeTest {
    @Test
    void strikeEach_shouldReachTheLiving() {
        final Player player = mock(Player.class);
        final Creature summon = mock(Creature.class);
        final Player dead = mock(Player.class);
        when(dead.isDead()).thenReturn(true);
        final Skill skill = mock(Skill.class);
        final SkillData data = mock(SkillData.class);
        when(data.getSkill(anyInt(), anyInt())).thenReturn(skill);

        try (MockedStatic<SkillData> skills = mockStatic(SkillData.class)) {
            skills.when(SkillData::getInstance).thenReturn(data);
            WorldLoopExtension.runInPass(
                    () -> new Casting().strikeEach(List.of(player, summon, dead), new SkillHolder(6149, 1)));
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        }

        verify(skill).applyEffects(player, player);
        verify(skill).applyEffects(summon, summon);
        verify(skill, never()).applyEffects(dead, dead);
    }

    @Test
    void killEach_shouldKillTheLiving_withNobodyToReward() {
        final Npc alive = mock(Npc.class);
        final Npc dead = mock(Npc.class);
        when(dead.isDead()).thenReturn(true);

        WorldLoopExtension.runInPass(() -> new Death().killEach(List.of(alive, dead)));
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));

        verify(alive).doDie(null);
        verify(dead, never()).doDie(any());
    }
}
