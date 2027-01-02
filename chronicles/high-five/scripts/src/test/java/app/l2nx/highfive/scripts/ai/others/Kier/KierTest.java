/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.Kier;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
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
class KierTest {
    private static final String TRUTH = "Q00115_TheOtherSideOfTruth";
    private static final String MERCHANT = "Q10283_RequestOfIceMerchant";
    private static final int COMPLETED = 99;

    /** Empty is a quest that has not begun, 99 one that is completed. */
    @ParameterizedTest(name = "The Other Side of Truth at {0}, Request of Ice Merchant at {1}")
    @CsvSource({
        ", , 32022-02.html",
        "8, , 32022-01.html",
        "99, , 32022-02.html",
        "99, 1, 32022-02.html",
        "99, 2, 32022-03.html",
        "99, 3, 32022-03.html",
        "99, 99, 32022-04.html"
    })
    void kier_shouldSpeakOfTheQuestUnderWay(Integer truth, Integer merchant, String page) {
        try (ScriptPlay play = new ScriptPlay(new Kier(new Quests()))) {
            WorldLoopExtension.runInPass(() -> {
                ScriptManager.getInstance().addNewQuest(new Quest(115, TRUTH));
                ScriptManager.getInstance().addNewQuest(new Quest(10283, MERCHANT));
            });
            final Player player = play.player();
            bring(play, player, TRUTH, truth);
            bring(play, player, MERCHANT, merchant);

            play.firstTalk(player, play.npc(32022));

            assertThat(play.pagesOf(player)).containsExactly(page);
        }
    }

    private static void bring(ScriptPlay play, Player player, String quest, Integer step) {
        if (step == null) {
            return;
        }

        if (step == COMPLETED) {
            play.finishQuest(player, quest);
        } else {
            play.startQuest(player, quest, step);
        }
    }
}
