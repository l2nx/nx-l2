/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import org.junit.jupiter.api.Test;

class CalledNpcTest {
    private final CalledNpc called = new CalledNpc();
    private final Npc npc = mock(Npc.class);
    private final Player caller = player(1);

    @Test
    void isThere_shouldBeFalse_beforeAnybodyCalled() {
        assertThat(called.isThere()).isFalse();
    }

    @Test
    void isThere_shouldEndWithTheDeath_whileTheBodyStillLies() {
        called.set(npc, caller);
        final boolean alive = called.isThere();
        when(npc.isDead()).thenReturn(true);

        assertThat(alive).isTrue();
        assertThat(called.isThere()).isFalse();
    }

    @Test
    void isThere_shouldOutlastTheDeath_untilTheKillIsTold() {
        final Attackable monster = mock(Attackable.class);
        called.set(monster, caller);
        when(monster.isDead()).thenReturn(true);
        when(monster.isKillUntold()).thenReturn(true, false);

        assertThat(called.isThere()).isTrue();
        assertThat(called.isThere()).isFalse();
    }

    @Test
    void isThere_shouldEnd_whenTheNpcLeavesAlive() {
        called.set(npc, caller);
        when(npc.isDecayed()).thenReturn(true);

        assertThat(called.isThere()).isFalse();
    }

    @Test
    void isCalledBy_shouldKnowTheCaller_afterTheDeath() {
        called.set(npc, caller);
        when(npc.isDead()).thenReturn(true);

        assertThat(called.isCalledBy(caller)).isTrue();
        assertThat(called.isCalledBy(player(2))).isFalse();
    }

    private static Player player(int objectId) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        return player;
    }
}
