/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.SSQElcadiasTent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SSQElcadiasTentTest {
    private static final int GRUFF_LOOKING_MAN = 32862;
    private static final int ELCADIA = 32784;
    private static final int TENT = 158;
    private static final Location INSIDE = new Location(89797, -238081, -9632);
    private static final Location OUTSIDE = new Location(43347, -87923, -2820);
    private static final List<String> QUESTS = List.of(
            "Q10292_SevenSignsGirlOfDoubt",
            "Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom",
            "Q10294_SevenSignsToTheMonasteryOfSilence",
            "Q10295_SevenSignsSolinasTomb",
            "Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal");
    private static final int FIRST_ID = 10292;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private DungeonStage stage;
    private ScriptPlay play;
    private Player player;
    private Npc guard;

    @BeforeEach
    void setUp() {
        stage = new DungeonStage();
        play = stage.play(new SSQElcadiasTent(new Reflections(), new Quests()));
        player = stage.player("Leona");
        guard = play.npc(GRUFF_LOOKING_MAN);
        WorldLoopExtension.runInPass(() -> {
            for (int i = 0; i < QUESTS.size(); i++) {
                ScriptManager.getInstance().addNewQuest(new Quest(FIRST_ID + i, QUESTS.get(i)));
            }
        });
    }

    @AfterEach
    void close() {
        stage.close();
    }

    @ParameterizedTest(name = "{0} quests done, the next one at step {1}: {2}")
    @CsvSource({
        "0, 0, false",
        "0, 1, false",
        "0, 2, true",
        "0, 8, true",
        "1, 0, true",
        "1, 1, true",
        "1, 8, true",
        "2, 0, true",
        "2, 1, false",
        "3, 0, false",
        "4, 0, false",
        "4, 2, false",
        "4, 3, true",
        "4, 4, false"
    })
    void guard_shouldLetIn_whomElcadiaExpects(int done, int step, boolean expected) {
        for (int i = 0; i < done; i++) {
            play.finishQuest(player, QUESTS.get(i));
        }
        if (step > 0) {
            play.startQuest(player, QUESTS.get(done), step);
        }

        play.talk(player, guard);

        if (expected) {
            assertThat(stage.templatesOfTheRuns()).containsExactly(TENT);
            verify(player).teleToLocation(INSIDE, stage.dungeon().getId(), 0);
            assertThat(play.pagesOf(player)).isEmpty();
        } else {
            assertThat(stage.templatesOfTheRuns()).isEmpty();
            verify(player, never()).teleToLocation(any(ILocational.class), anyInt(), anyInt());
            assertThat(play.pagesOf(player)).containsExactly("32862-01.html");
        }
    }

    @Test
    void firstClick_shouldOpenThePage_ofTheGuardAndOfElcadia() {
        play.firstTalk(player, guard);
        play.firstTalk(player, elcadiaOfANewTent());

        assertThat(play.pagesOf(player)).containsExactly("32862.html", "32784.html");
    }

    @Test
    void elcadia_shouldLetOutForGood() {
        final Npc elcadia = elcadiaOfANewTent();

        play.talk(player, elcadia);

        verify(player).teleToLocation(OUTSIDE, 0, 0);
        play.talk(player, guard);
        assertThat(stage.templatesOfTheRuns()).containsExactly(TENT, TENT);
    }

    private Npc elcadiaOfANewTent() {
        play.finishQuest(player, QUESTS.getFirst());
        play.talk(player, guard);
        return stage.bring(ELCADIA, stage.dungeon().getId());
    }
}
