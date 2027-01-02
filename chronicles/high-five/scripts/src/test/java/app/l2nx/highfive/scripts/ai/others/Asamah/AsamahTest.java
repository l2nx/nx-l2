/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.Asamah;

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
class AsamahTest {
    private static final int ASAMAH = 32115;
    private static final String PROOF = "Q00111_ElrokianHuntersProof";

    @ParameterizedTest(name = "the proof {0}: {1}")
    @CsvSource({"never begun, 32115-02.htm", "begun, 32115-02.htm", "completed, 32115-01.htm"})
    void asamah_shouldGreetAHunter_whoHasGivenTheProof(String proof, String page) {
        try (ScriptPlay play = new ScriptPlay(new Asamah(new Quests()))) {
            WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(111, PROOF)));
            final Player player = play.player();
            switch (proof) {
                case "begun" -> play.startQuest(player, PROOF, 1);
                case "completed" -> play.finishQuest(player, PROOF);
                default -> {}
            }

            play.firstTalk(player, play.npc(ASAMAH));

            assertThat(play.pagesOf(player)).containsExactly(page);
        }
    }
}
