/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00035_FindGlitteringJewelry.Q00035_FindGlitteringJewelry;
import app.l2nx.highfive.scripts.quests.Q00102_SeaOfSporesFever.Q00102_SeaOfSporesFever;
import app.l2nx.highfive.scripts.quests.Q00618_IntoTheFlame.Q00618_IntoTheFlame;
import java.util.List;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Who has destroyed some of the trophies before they hand them over is sent back to the hunt, so it goes on. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LostTrophiesTest {
    private static final Bag bag = new Bag();

    private static List<Arguments> kill_shouldGiveTheTrophy_alsoAfterTheHunt() {
        return List.of(
                Arguments.of(new Q00035_FindGlitteringJewelry(new Quests(), bag), 3, 20135, 7162),
                Arguments.of(new Q00102_SeaOfSporesFever(new Quests(), bag), 3, 20013, 966),
                Arguments.of(new Q00618_IntoTheFlame(new Quests(), bag), 3, 21274, 7265));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void kill_shouldGiveTheTrophy_alsoAfterTheHunt(Script script, int stepAfterTheHunt, int monster, int trophy) {
        bag.takeAll(null, trophy);
        try (ScriptPlay play = new ScriptPlay(script)) {
            final Player player = play.player();
            play.startQuest(player, script.getClass().getSimpleName(), stepAfterTheHunt);

            play.kill(player, monster);

            assertThat(bag.content()).containsEntry(trophy, 1L);
        }
    }
}
