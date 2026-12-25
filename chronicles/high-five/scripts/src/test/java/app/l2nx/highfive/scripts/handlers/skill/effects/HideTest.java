/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.util.StatSet;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class HideTest {
    private final Hide hide = new Hide(new StatSet(Map.of("name", "Hide")), null);

    /** Or whoever hides would take from the others the share of the monster they have fought for. */
    @Test
    void onStart_shouldEndTheHateOfWhoAimsAtThePlayer_andKeepTheDamage() {
        final Player player = mock(Player.class);
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        when(player.getAI()).thenReturn(mock(CreatureAI.class));
        final Attackable monster = mock(Attackable.class);
        when(monster.isAttackable()).thenReturn(true);
        when(monster.asAttackable()).thenReturn(monster);
        when(monster.getTarget()).thenReturn(player);
        when(monster.getAI()).thenReturn(mock(CreatureAI.class));

        try (MockedStatic<World> world = mockStatic(World.class)) {
            world.when(() -> World.forEachVisibleObject(eq(player), eq(Creature.class), any()))
                    .thenAnswer(call -> {
                        call.<Consumer<Creature>>getArgument(2).accept(monster);
                        return null;
                    });
            hide.onStart(player, player, null);
        }

        verify(monster).stopHatingEverybody();
        verify(monster, never()).clearAggroList();
    }
}
