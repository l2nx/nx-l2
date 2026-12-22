/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.items;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ActionType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ItemSkillsTemplateTest {
    /** A queued skill would run later without the potion being taken. */
    @ParameterizedTest(name = "casting: {0}")
    @ValueSource(booleans = {true, false})
    void onItemUse_shouldNotQueueTheSkillOfAPotion_whileThePlayerCasts(boolean casting) {
        final Skill skill = mock(Skill.class);
        when(skill.checkCondition(any(), any(), anyBoolean())).thenReturn(true);
        final SkillHolder holder = mock(SkillHolder.class);
        when(holder.getSkill()).thenReturn(skill);
        final Item potion = mock(Item.class, RETURNS_DEEP_STUBS);
        when(potion.isPotion()).thenReturn(true);
        when(potion.getTemplate().getDefaultAction()).thenReturn(ActionType.SKILL_REDUCE);
        when(potion.getTemplate().hasImmediateEffect()).thenReturn(true);
        when(potion.getEtcItem().getSkills()).thenReturn(new SkillHolder[] {holder});
        final Player player = mock(Player.class, RETURNS_DEEP_STUBS);
        when(player.isPlayer()).thenReturn(true);
        when(player.isCastingNow()).thenReturn(casting);
        when(player.destroyItem(any(), anyInt(), anyLong(), any(), anyBoolean()))
                .thenReturn(true);
        when(player.useMagic(skill, false, false)).thenReturn(true);

        final boolean used =
                WorldLoopExtension.callInPass(() -> new ItemSkillsTemplate().onItemUse(player, potion, false));

        assertThat(used).isEqualTo(!casting);
        verify(player, times(casting ? 0 : 1)).useMagic(skill, false, false);
        verify(player, times(casting ? 0 : 1)).destroyItem(any(), anyInt(), eq(1L), any(), anyBoolean());
    }
}
