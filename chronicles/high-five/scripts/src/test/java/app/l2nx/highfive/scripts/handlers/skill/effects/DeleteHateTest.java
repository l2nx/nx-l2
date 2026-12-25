/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.util.StatSet;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DeleteHateTest {
    private final DeleteHate deleteHate =
            new DeleteHate(new StatSet(Map.of("name", "DeleteHate")), new StatSet(Map.of("chance", 100)));

    /** Or a skill would take from everybody the share of the monster they have fought for. */
    @Test
    void onStart_shouldEndTheHate_andKeepTheDamage() {
        final Attackable monster = mock(Attackable.class);
        when(monster.isAttackable()).thenReturn(true);
        when(monster.asAttackable()).thenReturn(monster);
        when(monster.getAI()).thenReturn(mock(CreatureAI.class));

        deleteHate.onStart(null, monster, null);

        verify(monster).stopHatingEverybody();
        verify(monster, never()).clearAggroList();
    }
}
