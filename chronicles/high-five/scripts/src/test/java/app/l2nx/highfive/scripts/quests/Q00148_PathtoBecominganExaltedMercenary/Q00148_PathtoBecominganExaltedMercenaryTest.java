/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00148_PathtoBecominganExaltedMercenary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00147_PathtoBecominganEliteMercenary.Q00147_PathtoBecominganEliteMercenary;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00148_PathtoBecominganExaltedMercenaryTest {
    private static final String NAME = "Q00148_PathtoBecominganExaltedMercenary";
    private static final String QUEST_BEFORE = "Q00147_PathtoBecominganEliteMercenary";
    private static final int FIRST_CAPTAIN = 36481;
    private static final int LAST_CAPTAIN = 36489;
    private static final int ELITE_CERTIFICATE = 13767;
    private static final int TOP_ELITE_CERTIFICATE = 13768;

    private final Bag bag = new Bag();
    private final Quests quests = new Quests();
    private final ScriptPlay play = new ScriptPlay(new Q00148_PathtoBecominganExaltedMercenary(quests, bag));
    private final Player player = play.player();

    @BeforeEach
    void registerTheQuestBefore() {
        WorldLoopExtension.runInPass(() -> ScriptPlay.register(new Q00147_PathtoBecominganEliteMercenary(quests, bag)));
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "the castle {0}, certificates {1}, quest 147 completed {2}: {3}")
    @CsvSource({
        "1, 0, false, castle.htm",
        "1, 1, true, castle.htm",
        "0, 0, false, exalted-00.htm",
        "0, 0, true, exalted-00a.htm",
        "0, 1, false, exalted-01.htm",
        "0, 1, true, exalted-01.htm"
    })
    void captain_shouldAskForTheCastleFirst_thenForTheCertificate(
            int castleOfTheClan, int certificates, boolean questBeforeCompleted, String page) {
        final Clan clan = mock(Clan.class);
        when(clan.getCastleId()).thenReturn(castleOfTheClan);
        when(player.getClan()).thenReturn(clan);
        if (certificates > 0) {
            bag.with(ELITE_CERTIFICATE, certificates);
        }
        if (questBeforeCompleted) {
            play.finishQuest(player, QUEST_BEFORE);
        }

        play.talk(player, FIRST_CAPTAIN);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "captain {0}")
    @ValueSource(ints = {FIRST_CAPTAIN, LAST_CAPTAIN})
    void captain_shouldReplaceALostCertificate_once(int captain) {
        play.finishQuest(player, QUEST_BEFORE);

        play.click(player, captain, "exalted-00b.htm");
        play.click(player, captain, "exalted-00b.htm");
        play.click(player, captain, "exalted-02.htm");
        play.click(player, captain, "exalted-03.htm");

        assertThat(play.pagesOf(player))
                .containsExactly("exalted-00b.htm", "exalted-00b.htm", "exalted-02.htm", "exalted-03.htm");
        assertThat(bag.content()).isEqualTo(Map.of(ELITE_CERTIFICATE, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }

    @ParameterizedTest(name = "step {0}")
    @ValueSource(ints = {1, 2, 3})
    void captain_shouldOnlyRemindOfTheTask_untilBothPartsAreDone(int step) {
        play.startQuest(player, NAME, step);
        bag.with(ELITE_CERTIFICATE, 1);

        play.talk(player, FIRST_CAPTAIN);

        assertThat(play.pagesOf(player)).containsExactly("exalted-04.htm");
        assertThat(bag.content()).isEqualTo(Map.of(ELITE_CERTIFICATE, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
    }

    @ParameterizedTest(name = "captain {0}")
    @ValueSource(ints = {FIRST_CAPTAIN, LAST_CAPTAIN})
    void captain_shouldExchangeTheCertificates_once_whenBothPartsAreDone(int captain) {
        play.startQuest(player, NAME, 4);
        bag.with(ELITE_CERTIFICATE, 2);

        play.talk(player, captain);
        assertThat(play.pagesOf(player)).containsExactly("exalted-05.htm");
        play.talk(player, captain);

        assertThat(bag.content()).isEqualTo(Map.of(TOP_ELITE_CERTIFICATE, 1L));
    }

    @Test
    void quest_shouldEndWithoutASound() {
        play.startQuest(player, NAME, 4);

        play.talk(player, FIRST_CAPTAIN);

        verify(player, never()).tell(QuestSound.ITEMSOUND_QUEST_FINISH.getEvent());
    }
}
