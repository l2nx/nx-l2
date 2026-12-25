/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import org.junit.jupiter.api.Test;

class LoneFightTest {
    private final LoneFight fight = new LoneFight();
    private final Player player = player(11);
    private final Player other = player(12);

    @Test
    void isWonBy_shouldNameWhoHasStruckEveryBlow() {
        assertThat(fight.isWonBy(player)).isFalse();

        assertThat(fight.strike(player, true)).isTrue();
        assertThat(fight.strike(player, true)).isFalse();

        assertThat(fight.isWonBy(player)).isTrue();
        assertThat(fight.isWonBy(other)).isFalse();
    }

    @Test
    void isWonBy_shouldNameNobody_afterTheBlowOfAnother() {
        fight.strike(player, true);
        fight.strike(other, true);
        fight.strike(player, true);

        assertThat(fight.isWonBy(player)).isFalse();
        assertThat(fight.isWonBy(other)).isFalse();
    }

    @Test
    void isWonBy_shouldNameNobody_afterAnUnfairBlow() {
        fight.strike(player, false);
        fight.strike(player, true);
        assertThat(fight.isWonBy(player)).isFalse();

        final LoneFight second = new LoneFight();
        second.strike(player, true);
        second.strike(player, false);
        assertThat(second.isWonBy(player)).isFalse();
    }

    private static Player player(int handle) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(handle);
        return player;
    }
}
