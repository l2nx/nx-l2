/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.SSQElcadiasTent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal.Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SSQElcadiasTentTest {
    private static final int GRUFF_LOOKING_MAN = 32862;
    private static final List<String> QUESTS = List.of(
            "Q10292_SevenSignsGirlOfDoubt",
            "Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom",
            "Q10294_SevenSignsToTheMonasteryOfSilence",
            "Q10295_SevenSignsSolinasTomb",
            "Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal");
    private static final int FIRST_ID = 10292;

    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q10296_SevenSignsOneWhoSeeksThePowerOfTheSeal(new Quests(), new Bag()));
        player = play.player();
        // The last one is there already.
        WorldLoopExtension.runInPass(() -> {
            for (int i = 0; i < (QUESTS.size() - 1); i++) {
                ScriptManager.getInstance().addNewQuest(new Quest(FIRST_ID + i, QUESTS.get(i)));
            }
        });
    }

    @AfterEach
    void close() {
        play.close();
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
        final SSQElcadiasTent tent = mock(
                SSQElcadiasTent.class,
                call -> "onTalk".equals(call.getMethod().getName()) ? call.callRealMethod() : null);

        WorldLoopExtension.runInPass(() -> tent.onTalk(play.npc(GRUFF_LOOKING_MAN), player));

        assertThat(mockingDetails(tent).getInvocations())
                .filteredOn(call -> "enterInstance".equals(call.getMethod().getName()))
                .hasSize(expected ? 1 : 0);
    }
}
