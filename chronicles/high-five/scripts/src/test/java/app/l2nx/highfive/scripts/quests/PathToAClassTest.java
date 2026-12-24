/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00402_PathOfTheHumanKnight.Q00402_PathOfTheHumanKnight;
import app.l2nx.highfive.scripts.quests.Q00404_PathOfTheHumanWizard.Q00404_PathOfTheHumanWizard;
import app.l2nx.highfive.scripts.quests.Q00405_PathOfTheCleric.Q00405_PathOfTheCleric;
import app.l2nx.highfive.scripts.quests.Q00406_PathOfTheElvenKnight.Q00406_PathOfTheElvenKnight;
import app.l2nx.highfive.scripts.quests.Q00408_PathOfTheElvenWizard.Q00408_PathOfTheElvenWizard;
import app.l2nx.highfive.scripts.quests.Q00409_PathOfTheElvenOracle.Q00409_PathOfTheElvenOracle;
import app.l2nx.highfive.scripts.quests.Q00410_PathOfThePalusKnight.Q00410_PathOfThePalusKnight;
import app.l2nx.highfive.scripts.quests.Q00411_PathOfTheAssassin.Q00411_PathOfTheAssassin;
import app.l2nx.highfive.scripts.quests.Q00412_PathOfTheDarkWizard.Q00412_PathOfTheDarkWizard;
import app.l2nx.highfive.scripts.quests.Q00413_PathOfTheShillienOracle.Q00413_PathOfTheShillienOracle;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.List;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Who has walked the path hears from the master where to go with the mark, until they have changed the class for it. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PathToAClassTest {
    private static final Bag bag = new Bag();

    private static List<Arguments> master_shouldSendOnWithTheMark_whoHasFinished() {
        return List.of(
                Arguments.of(new Q00402_PathOfTheHumanKnight(new Quests(), bag), 30417, 1161, "30417-04.htm"),
                Arguments.of(new Q00404_PathOfTheHumanWizard(new Quests(), bag), 30391, 1292, "30391-03.htm"),
                Arguments.of(new Q00405_PathOfTheCleric(new Quests(), bag), 30022, 1201, "30022-04.htm"),
                Arguments.of(new Q00406_PathOfTheElvenKnight(new Quests(), bag), 30327, 1204, "30327-04.htm"),
                Arguments.of(new Q00408_PathOfTheElvenWizard(new Quests(), bag), 30414, 1230, "30414-05.htm"),
                Arguments.of(
                        new Q00409_PathOfTheElvenOracle(
                                new Quests(), bag, mock(Spawns.class), mock(NpcAi.class), mock(Speech.class)),
                        30293,
                        1235,
                        "30293-04.htm"),
                Arguments.of(new Q00410_PathOfThePalusKnight(new Quests(), bag), 30329, 1244, "30329-04.htm"),
                Arguments.of(new Q00411_PathOfTheAssassin(new Quests(), bag), 30416, 1252, "30416-04.htm"),
                Arguments.of(new Q00412_PathOfTheDarkWizard(new Quests(), bag), 30421, 1261, "30421-04.htm"),
                Arguments.of(new Q00413_PathOfTheShillienOracle(new Quests(), bag), 30330, 1270, "30330-04.htm"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void master_shouldSendOnWithTheMark_whoHasFinished(Script script, int master, int mark, String page) {
        try (ScriptPlay play = new ScriptPlay(script)) {
            final Player player = play.player();
            play.finishQuest(player, script.getClass().getSimpleName());

            play.talk(player, master);
            WorldLoopExtension.runInPass(() -> bag.give(player, mark, 1));
            play.talk(player, master);

            assertThat(play.pagesOf(player)).containsExactly("alreadycompleted.htm", page);
        }
    }
}
