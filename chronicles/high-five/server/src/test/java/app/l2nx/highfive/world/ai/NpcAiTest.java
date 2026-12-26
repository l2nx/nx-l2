/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import org.junit.jupiter.api.Test;

class NpcAiTest {
    private final NpcAi ai = new NpcAi();
    private final Attackable npc = mock(Attackable.class);

    @Test
    void forgetHate_shouldLeaveNobodyToAttack() {
        when(npc.asAttackable()).thenReturn(npc);

        ai.forgetHate(npc);

        verify(npc).stopHatingEverybody();
        verify(npc, never()).clearAggroList();
    }

    @Test
    void attack_shouldBeAnOrder_whichNoOwnChoiceOfTheNpcWouldAllow() {
        final Player enemy = mock(Player.class);
        final CreatureAI own = mock(CreatureAI.class);
        when(npc.asAttackable()).thenReturn(npc);
        when(npc.isAttackable()).thenReturn(true);
        when(npc.getAI()).thenReturn(own);

        ai.attack(npc, enemy, 7);

        verify(npc).attackByOrder(enemy, 7);
        verify(own).setIntentionAttack(enemy);
    }

    @Test
    void enemyOf_shouldBeWhomTheNpcHatesMost() {
        final Player enemy = mock(Player.class);
        when(npc.asAttackable()).thenReturn(npc);
        when(npc.getMostHated()).thenReturn(enemy);

        assertThat(ai.enemyOf(npc)).isSameAs(enemy);
    }

    @Test
    void enemyOf_shouldNameTheNpcAndItsType_whenTheDataMakeItNoMonster() {
        final Npc keeper = mock(Npc.class, RETURNS_DEEP_STUBS);
        when(keeper.asAttackable()).thenReturn(null);
        when(keeper.getId()).thenReturn(18_808);
        when(keeper.getTemplate().getType()).thenReturn("Folk");

        assertThatThrownBy(() -> ai.enemyOf(keeper))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("18808")
                .hasMessageContaining("Folk");
    }

    @Test
    void intentionOf_shouldSayWhatTheNpcIsAbout() {
        final CreatureAI own = mock(CreatureAI.class);
        when(npc.getAI()).thenReturn(own);
        when(own.getIntention()).thenReturn(Intention.ACTIVE);

        assertThat(ai.intentionOf(npc)).isEqualTo(Intention.ACTIVE);
    }
}
