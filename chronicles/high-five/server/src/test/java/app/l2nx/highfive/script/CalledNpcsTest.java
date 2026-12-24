/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import org.junit.jupiter.api.Test;

class CalledNpcsTest {
    private final CalledNpcs called = new CalledNpcs();

    @Test
    void thereFor_shouldKnowThePlayer_whoIsBackInTheGame() {
        final Npc first = mock(Npc.class);
        final Npc second = mock(Npc.class);
        called.add(first, player(1));
        called.add(second, player(2));

        assertThat(called.thereFor(player(1))).containsExactly(first);
        assertThat(called.isAnyThereFor(player(3))).isFalse();
    }

    @Test
    void thereFor_shouldLeaveOutWhoHasLeft() {
        final Npc npc = mock(Npc.class);
        called.add(npc, player(1));
        when(npc.isDecayed()).thenReturn(true);

        assertThat(called.isAnyThereFor(player(1))).isFalse();
    }

    private static Player player(int objectId) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        return player;
    }
}
