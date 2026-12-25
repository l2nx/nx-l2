/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.entity.actor.Attackable;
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
    void intentionOf_shouldSayWhatTheNpcIsAbout() {
        final CreatureAI own = mock(CreatureAI.class);
        when(npc.getAI()).thenReturn(own);
        when(own.getIntention()).thenReturn(Intention.ACTIVE);

        assertThat(ai.intentionOf(npc)).isEqualTo(Intention.ACTIVE);
    }
}
