/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00147_PathtoBecominganEliteMercenary;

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
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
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
class Q00147_PathtoBecominganEliteMercenaryTest {
    private static final String NAME = "Q00147_PathtoBecominganEliteMercenary";
    private static final int FIRST_CAPTAIN = 36481;
    private static final int LAST_CAPTAIN = 36489;
    private static final int ORDINARY_CERTIFICATE = 13766;
    private static final int ELITE_CERTIFICATE = 13767;

    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00147_PathtoBecominganEliteMercenary(new Quests(), bag));
    private final Player player = play.player();

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "the castle {0}: {1}")
    @CsvSource({"0, elite-01.htm", "1, castle.htm"})
    void captain_shouldRefuseAClanWithACastle(int castleOfTheClan, String page) {
        final Clan clan = mock(Clan.class);
        when(clan.getCastleId()).thenReturn(castleOfTheClan);
        when(player.getClan()).thenReturn(clan);

        play.talk(player, FIRST_CAPTAIN);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "captain {0}")
    @ValueSource(ints = {FIRST_CAPTAIN, LAST_CAPTAIN})
    void captain_shouldGiveOneOrdinaryCertificate_beforeTheQuestBegins(int captain) {
        play.talk(player, captain);
        play.click(player, captain, "elite-02.htm");
        play.click(player, captain, "elite-02.htm");
        play.click(player, captain, "elite-03.htm");
        play.click(player, captain, "elite-04.htm");

        assertThat(play.pagesOf(player))
                .containsExactly("elite-01.htm", "elite-02.htm", "elite-02a.htm", "elite-03.htm", "elite-04.htm");
        assertThat(bag.content()).isEqualTo(Map.of(ORDINARY_CERTIFICATE, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }

    @ParameterizedTest(name = "step {0}")
    @ValueSource(ints = {1, 2, 3})
    void captain_shouldOnlyRemindOfTheTask_untilBothPartsAreDone(int step) {
        play.startQuest(player, NAME, step);
        bag.with(ORDINARY_CERTIFICATE, 1);

        play.talk(player, FIRST_CAPTAIN);

        assertThat(play.pagesOf(player)).containsExactly("elite-05.htm");
        assertThat(bag.content()).isEqualTo(Map.of(ORDINARY_CERTIFICATE, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
    }

    @ParameterizedTest(name = "captain {0}")
    @ValueSource(ints = {FIRST_CAPTAIN, LAST_CAPTAIN})
    void captain_shouldExchangeTheCertificates_once_whenBothPartsAreDone(int captain) {
        play.startQuest(player, NAME, 4);
        bag.with(ORDINARY_CERTIFICATE, 2);

        play.talk(player, captain);
        assertThat(play.pagesOf(player)).containsExactly("elite-06.htm");
        play.talk(player, captain);

        assertThat(bag.content()).isEqualTo(Map.of(ELITE_CERTIFICATE, 1L));
    }

    @Test
    void quest_shouldEndWithoutASound() {
        play.startQuest(player, NAME, 4);

        play.talk(player, FIRST_CAPTAIN);

        verify(player, never()).tell(QuestSound.ITEMSOUND_QUEST_FINISH.getEvent());
    }
}
