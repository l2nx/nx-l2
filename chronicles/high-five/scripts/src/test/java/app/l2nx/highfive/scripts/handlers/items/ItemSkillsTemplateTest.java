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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ItemSkillsTemplateTest {
    private static final int SCROLL = 1538;

    private final Player player = mock(Player.class, RETURNS_DEEP_STUBS);
    private final Item item = mock(Item.class, RETURNS_DEEP_STUBS);

    @BeforeEach
    void playerHoldsAPotion() {
        when(player.isPlayer()).thenReturn(true);
        when(player.destroyItem(any(), anyInt(), anyLong(), any(), anyBoolean()))
                .thenReturn(true);
        when(item.isPotion()).thenReturn(true);
        when(item.getTemplate().getDefaultAction()).thenReturn(ActionType.SKILL_REDUCE);
        when(item.getTemplate().hasImmediateEffect()).thenReturn(true);
    }

    /** What the handler takes itself is not queued behind a cast; the skill of a scroll takes the scroll, so it is. */
    @ParameterizedTest(
            name = "casting {0}, the skill takes the item {1}: skill asked for {2} times, item taken {3} times")
    @CsvSource({"false, false, 1, 1", "true, false, 0, 0", "true, true, 1, 0"})
    void onItemUse_shouldQueueOnlyWhatPaysWhenItRuns(boolean casting, boolean paysItself, int asked, int taken) {
        final Skill skill = skill(paysItself ? SCROLL : 0);
        holds(skill);
        when(player.isCastingNow()).thenReturn(casting);
        when(player.useMagic(skill, false, false)).thenReturn(!casting);

        use();

        verify(player, times(asked)).useMagic(skill, false, false);
        verify(player, times(taken)).destroyItem(any(), anyInt(), eq(1L), any(), anyBoolean());
    }

    @Test
    void onItemUse_shouldTakeACocktail_whoseSecondSkillWaitsForTheFirst() {
        final Skill first = skill(0);
        final Skill second = skill(0);
        holds(first, second);
        when(player.useMagic(first, false, false)).thenReturn(true);

        assertThat(use()).isTrue();

        verify(player).destroyItem(any(), anyInt(), eq(1L), any(), anyBoolean());
    }

    private boolean use() {
        return WorldLoopExtension.callInPass(() -> new ItemSkillsTemplate().onItemUse(player, item, false));
    }

    private static Skill skill(int takes) {
        final Skill skill = mock(Skill.class);
        when(skill.checkCondition(any(), any(), anyBoolean())).thenReturn(true);
        when(skill.getItemConsumeId()).thenReturn(takes);
        return skill;
    }

    private void holds(Skill... skills) {
        final SkillHolder[] holders = new SkillHolder[skills.length];
        for (int i = 0; i < skills.length; i++) {
            holders[i] = mock(SkillHolder.class);
            when(holders[i].getSkill()).thenReturn(skills[i]);
        }
        when(item.getEtcItem().getSkills()).thenReturn(holders);
    }
}
