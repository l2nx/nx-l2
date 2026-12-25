/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pvp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.fame.FameSettings;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The kills of players are played on the server. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.FAME")
class KillsTest {
    /** Less than for its owner, 10,800 at most, and it is no murder that the client counts. */
    @ParameterizedTest(name = "{0} murders before: {1}")
    @CsvSource({"0, 90", "10, 990", "200, 10800"})
    void count_shouldBringTheKarmaOfAPet_whenAPetOfSomebodyWithoutAFlagIsKilled(int murders, int karma) {
        final Player killer = mock(Player.class);
        final Player owner = mock(Player.class);
        final Summon pet = mock(Summon.class);
        when(pet.isPlayable()).thenReturn(true);
        when(pet.isSummon()).thenReturn(true);
        when(pet.controller()).thenReturn(owner);

        final int counted = WorldLoopExtension.callInPass(() -> {
            Kills.setMurders(killer, murders);
            Kills.count(killer, pet);
            return Kills.murders(killer);
        });

        assertThat(WorldLoopExtension.callInPass(() -> Karma.of(killer))).isEqualTo(karma);
        assertThat(counted).isEqualTo(murders);
    }

    @Test
    void buyOffMurder_shouldTakeTheFameAndOneMurder_andNoneOfThePvpKills() {
        final Player player = mock(Player.class);
        final ChangedSetting<FameSettings> mostFame = ChangedSetting.of(GameSettings.FAME, "most=100000");
        try {
            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                Fame.set(player, 6_000);
                Kills.setMurders(player, 3);
                Kills.setWon(player, 7);
                Kills.buyOffMurder(player, 5_000);
                return List.of(Fame.of(player), Kills.murders(player), Kills.won(player));
            });

            assertThat(actual).containsExactly(1_000, 2, 7);
            verify(player).updateUserInfo();
        } finally {
            mostFame.close();
        }
    }
}
