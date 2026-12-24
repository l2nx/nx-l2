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
import app.l2nx.highfive.entity.actor.Summon;
import org.junit.jupiter.api.Test;

class KillTest {
    private final Player player = mock(Player.class);
    private final Summon summon = mock(Summon.class);

    @Test
    void attacker_shouldBeTheSummon_onlyWhenItStruckAndIsStillThere() {
        final Kill byPlayer = new Kill(player, mock(Npc.class), false);
        final Kill bySummon = byPlayer.toBuilder().bySummon(true).build();
        assertThat(bySummon.attacker()).as("gone by now").isSameAs(player);

        when(player.getSummon()).thenReturn(summon);

        assertThat(byPlayer.attacker()).isSameAs(player);
        assertThat(bySummon.attacker()).isSameAs(summon);
    }
}
