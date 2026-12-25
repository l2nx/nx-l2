/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.village_master.FirstClassTransferTalk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FirstClassTransferTalkTest {
    @ParameterizedTest(name = "{0}, {1}: {2}")
    @CsvSource({
        "30026, FIGHTER, 30026_fighter.html",
        "30026, MAGE, 30026_no.html",
        "30031, MAGE, 30031_mystic.html",
        "30031, FIGHTER, 30031_no.html",
        "30026, WARRIOR, 30026_transfer_1.html",
        "30026, DUELIST, 30026_transfer_2.html",
        "32160, DARK_MAGE, 32160_mystic.html",
        "32160, ELVEN_MAGE, 32160_no.html"
    })
    void headMaster_shouldTellWhoeverTheyTeach(int master, PlayerClass played, String page) {
        try (ScriptPlay play = new ScriptPlay(new FirstClassTransferTalk())) {
            final Player player = play.player();
            when(player.getPlayerClass()).thenReturn(played);

            play.talk(player, master);

            assertThat(play.pagesOf(player)).containsExactly(page);
        }
    }
}
