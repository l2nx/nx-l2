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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ActionType;
import app.l2nx.highfive.item.PlayerInventory;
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
    private final PlayerInventory bag = mock(PlayerInventory.class);

    @BeforeEach
    void playerHoldsAPotion() {
        when(player.isPlayer()).thenReturn(true);
        when(player.controller()).thenReturn(player);
        when(player.useUp(any(), any(), anyLong())).thenCallRealMethod();
        when(player.getInventory()).thenReturn(bag);
        when(bag.getItemByObjectId(anyInt())).thenReturn(item);
        when(bag.destroyItem(any(), eq(item), anyLong(), any(), any())).thenReturn(item);
        when(item.getCount()).thenReturn(5L);
        when(item.isPotion()).thenReturn(true);
        when(item.getTemplate().getDefaultAction()).thenReturn(ActionType.SKILL_REDUCE);
        when(item.getTemplate().hasImmediateEffect()).thenReturn(true);
    }

    /** What the handler takes itself is not queued behind a cast; the skill of a scroll takes the scroll, so it is. */
    @ParameterizedTest(
            name = "casting {0}, the skill takes the item {1}: skill asked for {2} times, item taken {3} times")
    @CsvSource({"false, false, 1, 1", "true, false, 0, 0", "true, true, 1, 0"})
    void onItemUse_shouldQueueOnlyWhatPaysWhenItRuns(boolean casting, boolean paysItself, int asked, int taken) {
        final Skill skill = skill(paysItself ? SCROLL : 0, 500);
        holds(skill);
        when(player.isCastingNow()).thenReturn(casting);
        when(player.useMagic(skill, false, false)).thenReturn(!casting);

        use();

        verify(player, times(asked)).useMagic(skill, false, false);
        verify(bag, times(taken)).destroyItem(any(), eq(item), eq(1L), any(), any());
    }

    @Test
    void onItemUse_shouldGiveEveryBuffOfACocktail() {
        final Skill might = skill(0, 0);
        final Skill haste = skill(0, 0);
        holds(might, haste);

        assertThat(use()).isTrue();

        verify(player).doSimultaneousCast(might);
        verify(player).doSimultaneousCast(haste);
        verify(bag).destroyItem(any(), eq(item), eq(1L), any(), any());
    }

    /** Else the first buff would be free, as often as the player drinks. */
    @Test
    void onItemUse_shouldCastNothingAndKeepTheCocktail_whenItsSecondSkillIsRefused() {
        final Skill might = skill(0, 0);
        final Skill haste = skill(0, 0);
        holds(might, haste);
        when(player.checkDoCastConditions(haste)).thenReturn(false);

        assertThat(use()).isFalse();

        verify(player, never()).doSimultaneousCast(any());
        verify(player, never()).useMagic(any(), anyBoolean(), anyBoolean());
        verify(bag, never()).destroyItem(any(), any(Item.class), anyLong(), any(), any());
    }

    /** Else the second scroll would be gone although its skill is refused. */
    @ParameterizedTest(name = "a skill of {0} ms beside another: taken {1} times")
    @CsvSource({"500, 0", "0, 1"})
    void onItemUse_shouldKeepAScroll_whileAnotherIsCastBesideIt(int hitTime, int taken) {
        final Skill skill = skill(0, hitTime);
        when(skill.isSimultaneousCast()).thenReturn(true);
        holds(skill);
        when(player.isCastingSimultaneouslyNow()).thenReturn(true);

        use();

        verify(player, times(taken)).doSimultaneousCast(skill);
        verify(bag, times(taken)).destroyItem(any(), eq(item), eq(1L), any(), any());
    }

    /** Used, it would start its reuse. */
    @Test
    void onItemUse_shouldNotCountAsUsed_whenTheSkillThatTakesTheScrollIsRefused() {
        final Skill skill = skill(SCROLL, 500);
        holds(skill);
        when(player.useMagic(skill, false, false)).thenReturn(true);
        when(player.checkDoCastConditions(skill)).thenReturn(false);

        assertThat(use()).isFalse();

        verify(player, never()).useMagic(any(), anyBoolean(), anyBoolean());
    }

    private boolean use() {
        return WorldLoopExtension.callInPass(() -> new ItemSkillsTemplate().onItemUse(player, item, false));
    }

    private Skill skill(int takes, int hitTime) {
        final Skill skill = mock(Skill.class);
        when(skill.getHitTime()).thenReturn(hitTime);
        when(player.checkDoCastConditions(skill)).thenReturn(true);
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
