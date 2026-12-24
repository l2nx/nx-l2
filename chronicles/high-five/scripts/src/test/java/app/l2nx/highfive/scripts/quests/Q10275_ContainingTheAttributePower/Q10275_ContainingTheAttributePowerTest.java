/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10275_ContainingTheAttributePower;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10275_ContainingTheAttributePowerTest {
    private static final String NAME = "Q10275_ContainingTheAttributePower";
    private static final int RECKLESS_SPRITE_OF_WATER = 27380;
    private static final int PIECE_OF_WATER = 13861;
    private static final int YINS_SWORD = 13845;
    private static final int YANGS_SWORD = 13881;

    @ParameterizedTest(name = "at step {0} with the sword {1}: {2}")
    @CsvSource({
        "2, " + YINS_SWORD + ", 0",
        "3, " + YINS_SWORD + ", 1",
        "3, " + YANGS_SWORD + ", 0",
        "5, " + YINS_SWORD + ", 1",
        "8, " + YINS_SWORD + ", 0"
    })
    void sprite_shouldBeCaught_onlyWithTheSwordOfItsMaster(int step, int sword, long pieces) {
        final Bag bag = new Bag();
        final Weapon weapon = mock(Weapon.class);
        when(weapon.getId()).thenReturn(sword);
        try (ScriptPlay play =
                new ScriptPlay(new Q10275_ContainingTheAttributePower(new Quests(), bag, mock(Casting.class)))) {
            final Player player = play.player();
            when(player.getActiveWeaponItem()).thenReturn(weapon);
            play.startQuest(player, NAME, step);

            play.kill(player, RECKLESS_SPRITE_OF_WATER);

            assertThat(bag.count(player, PIECE_OF_WATER)).isEqualTo(pieces);
        }
    }
}
